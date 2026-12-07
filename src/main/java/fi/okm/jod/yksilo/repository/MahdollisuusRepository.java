/*
 * Copyright (c) 2025 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.repository;

import fi.okm.jod.yksilo.domain.Kieli;
import fi.okm.jod.yksilo.dto.MahdollisuusDto;
import fi.okm.jod.yksilo.dto.SuunnitelmaEhdotusDto;
import fi.okm.jod.yksilo.entity.MahdollisuusView;
import fi.okm.jod.yksilo.entity.MahdollisuusView_;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.jpa.domain.JpaSort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.NativeQuery;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface MahdollisuusRepository extends JpaRepository<MahdollisuusView, UUID> {

  @Query(
      //  HQL
      //  COUNT counts the number of matching osaamiset (normal SQL aggregation function),
      //  while SIZE returns the total number of osaamiset in the Mahdollisuus.
      //  The j.id in GROUP BY is needed because SIZE() becomes a correlated
      //  subquery that refers to the j.id.
      """
          SELECT NEW fi.okm.jod.yksilo.dto.SuunnitelmaEhdotusDto(
            k.id,
            k.tyyppi as koulutusmahdollisuusTyyppi,
            CAST(k.kesto.mediaani AS double) as kestoMediaani,
            CAST(k.kesto.maksimi AS double) as kestoMaksimi,
            CAST(k.kesto.minimi AS double) as kestoMinimi,
            CAST(COUNT(osaamiset) AS double) / SIZE(osaamiset) as matchRatio,
            COUNT(osaamiset) as hits
          )
          FROM Koulutusmahdollisuus k
          JOIN k.jakaumat j
          JOIN j.arvot osaamiset
          WHERE k.aktiivinen = true AND j.tyyppi = 'OSAAMINEN'
          AND osaamiset.arvo IN :missingOsaamiset
          GROUP BY k.id, j.id
          ORDER BY matchRatio DESC
          """)
  List<SuunnitelmaEhdotusDto> getPolunVaiheSuggestions(Collection<String> missingOsaamiset);

  @Transactional(readOnly = true)
  default List<MahdollisuusDto> findMahdollisuusIds(Kieli lang, Sort.Direction direction) {
    return findByKieli(lang, collate(direction, lang));
  }

  @Transactional(readOnly = true)
  default List<UUID> searchBy(String query, Kieli lang) {
    var text = query.trim();
    // Split on spaces, hyphens, slashes and other punctuation, so "UX/UI-suunnittelija" becomes
    // "UX", "UI" and "suunnittelija". Keep + and # so "C++" and "C#" stay words. Put the longest
    // word first because the query searches the index with it. Drop one-letter words: they yield
    // no trigrams, so they cannot use the index and match nearly every row.
    var tokens =
        Arrays.stream(text.split("[^\\p{L}\\p{M}\\p{N}+#]+"))
            .filter(t -> t.length() > 1)
            .distinct()
            .sorted(Comparator.comparingInt(String::length).reversed())
            .toArray(String[]::new);
    if (tokens.length == 0) {
      return List.of();
    }
    var patterns = Arrays.stream(tokens).map(t -> "%" + t + "%").toArray(String[]::new);
    return searchByImpl(text, tokens, patterns, tokens[0], patterns[0], lang.name());
  }

  private JpaSort collate(Direction direction, Kieli lang) {
    var collation =
        switch (lang) {
          case FI -> "fi-x-icu";
          case SV -> "sv-x-icu";
          case EN -> "en-x-icu";
        };
    // Note. collate is HQL extension
    return JpaSort.unsafe(
            direction, "collate(trim(" + MahdollisuusView_.OTSIKKO + ") as `" + collation + "`)")
        .and(direction, MahdollisuusView_.id);
  }

  @Query(
      """
          SELECT NEW fi.okm.jod.yksilo.dto.MahdollisuusDto(
                mv.id,
                mv.tyyppi,
                mv.ammattiryhma,
                mv.aineisto,
                mv.koulutusTyyppi,
                mv.maakunnat,
                mv.toimialat,
                mv.koulutusalat,
                mv.kesto,
                mv.kestoMinimi,
                mv.kestoMaksimi
          )
          FROM MahdollisuusView mv WHERE mv.kieli = :kieli
          """)
  List<MahdollisuusDto> findByKieli(Kieli kieli, JpaSort sort);

  @NativeQuery(
      """
          SELECT m.id
          FROM (SELECT kk.koulutusmahdollisuus_id AS id,
                       (similarity(kk.otsikko, :text) * 2 + similarity(kk.tiivistelma, :text) +
                        similarity(kk.kuvaus, :text)) AS similarity,
                       (kk.otsikko ILIKE ALL (CAST(:patterns AS text[]))
                        OR kk.tiivistelma ILIKE ALL (CAST(:patterns AS text[]))
                        OR kk.kuvaus ILIKE ALL (CAST(:patterns AS text[]))) AS exact,
                       CASE WHEN kk.otsikko ILIKE ALL (CAST(:patterns AS text[])) THEN 0
                            WHEN (kk.otsikko ILIKE :anchorPattern OR :anchor <% kk.otsikko)
                                 AND NOT EXISTS (SELECT 1 FROM unnest(CAST(:tokens AS text[]), CAST(:patterns AS text[])) AS q(t, p)
                                                 WHERE NOT (kk.otsikko ILIKE q.p OR (length(q.t) >= 6 AND q.t <% kk.otsikko))) THEN 1
                            ELSE 2 END AS title_tier
                FROM koulutusmahdollisuus_kaannos kk JOIN yksilo.koulutusmahdollisuus k ON kk.koulutusmahdollisuus_id = k.id
                WHERE kk.kaannos_key = :lang
                  AND k.aktiivinen = TRUE
                  AND (
                    ((kk.otsikko ILIKE :anchorPattern OR :anchor <% kk.otsikko)
                        AND NOT EXISTS (SELECT 1 FROM unnest(CAST(:tokens AS text[]), CAST(:patterns AS text[])) AS q(t, p)
                                        WHERE NOT (kk.otsikko ILIKE q.p OR (length(q.t) >= 6 AND q.t <% kk.otsikko))))
                        OR (kk.tiivistelma ILIKE :anchorPattern
                            AND kk.tiivistelma ILIKE ALL (CAST(:patterns AS text[])))
                        OR (kk.kuvaus ILIKE :anchorPattern
                            AND kk.kuvaus ILIKE ALL (CAST(:patterns AS text[]))))
                UNION ALL
                SELECT tk.tyomahdollisuus_id AS id,
                       (similarity(tk.otsikko, :text) * 2 + similarity(tk.tiivistelma, :text) +
                        similarity(tk.kuvaus, :text)) AS similarity,
                       (tk.otsikko ILIKE ALL (CAST(:patterns AS text[]))
                        OR tk.tiivistelma ILIKE ALL (CAST(:patterns AS text[]))
                        OR tk.kuvaus ILIKE ALL (CAST(:patterns AS text[]))) AS exact,
                       CASE WHEN tk.otsikko ILIKE ALL (CAST(:patterns AS text[])) THEN 0
                            WHEN (tk.otsikko ILIKE :anchorPattern OR :anchor <% tk.otsikko)
                                 AND NOT EXISTS (SELECT 1 FROM unnest(CAST(:tokens AS text[]), CAST(:patterns AS text[])) AS q(t, p)
                                                 WHERE NOT (tk.otsikko ILIKE q.p OR (length(q.t) >= 6 AND q.t <% tk.otsikko))) THEN 1
                            ELSE 2 END AS title_tier
                FROM tyomahdollisuus_kaannos tk JOIN yksilo.tyomahdollisuus t ON tk.tyomahdollisuus_id = t.id
                WHERE tk.kaannos_key = :lang
                  AND t.aktiivinen = TRUE
                  AND (
                    ((tk.otsikko ILIKE :anchorPattern OR :anchor <% tk.otsikko)
                        AND NOT EXISTS (SELECT 1 FROM unnest(CAST(:tokens AS text[]), CAST(:patterns AS text[])) AS q(t, p)
                                        WHERE NOT (tk.otsikko ILIKE q.p OR (length(q.t) >= 6 AND q.t <% tk.otsikko))))
                        OR (tk.tiivistelma ILIKE :anchorPattern
                            AND tk.tiivistelma ILIKE ALL (CAST(:patterns AS text[])))
                        OR (tk.kuvaus ILIKE :anchorPattern
                            AND tk.kuvaus ILIKE ALL (CAST(:patterns AS text[]))))) m
          ORDER BY m.title_tier, m.exact DESC NULLS LAST, m.similarity DESC NULLS LAST;
          """)
  List<UUID> searchByImpl(
      String text,
      String[] tokens,
      String[] patterns,
      String anchor,
      String anchorPattern,
      String lang);
}
