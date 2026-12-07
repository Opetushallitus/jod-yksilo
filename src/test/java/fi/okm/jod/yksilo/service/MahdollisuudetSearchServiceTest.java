/*
 * Copyright (c) 2026 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.service;

import static org.assertj.core.api.Assertions.assertThat;

import fi.okm.jod.yksilo.domain.Kieli;
import fi.okm.jod.yksilo.dto.MahdollisuusDto;
import fi.okm.jod.yksilo.service.ehdotus.MahdollisuudetService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

@Transactional
@Sql("/data/tyomahdollisuudet.sql")
@Import({MahdollisuudetSearchService.class, MahdollisuudetService.class})
class MahdollisuudetSearchServiceTest extends AbstractServiceTest {

  private static final UUID X = UUID.fromString("ca466237-ce1d-4aca-9f9b-2ed566ef4f94");
  private static final UUID Y = UUID.fromString("cd5bb0b2-d09d-45e0-96e5-6c0c9a37a949");

  private static final UUID Z = UUID.fromString("af34f11f-05b5-434c-963a-df6d89a2149b");

  @Autowired private MahdollisuudetSearchService searchService;

  @BeforeEach
  void setUpTitle() {
    update(X, "UX/UI-suunnittelija", "Kuvaus");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "UX suunnittelija",
        "suunnittelija UX",
        "suunnittelija (UX)",
        "ux suunittelija",
        "UX suunnittelija k"
      })
  void shouldFindTitleByWordsInAnyOrderAndWithTypos(String query) {
    assertThat(search(query)).contains(X);
  }

  @ParameterizedTest
  @ValueSource(strings = {"UX insinööri", "ux suunt", "ux suunnistaja"})
  void shouldNotFindTitleWhenAWordDoesNotMatch(String query) {
    assertThat(search(query)).doesNotContain(X);
  }

  @Test
  void shouldNotApplyTypoToleranceToDescription() {
    update(Y, "Muu työ", "Toimit suunnittelijana");

    assertThat(search("suunittelija")).contains(X).doesNotContain(Y);
  }

  @ParameterizedTest
  @ValueSource(strings = {"   ", "u n a"})
  void shouldReturnNothingForQueryWithoutWords(String query) {
    assertThat(search(query)).isEmpty();
  }

  @Test
  void shouldRankTitleMatchesBeforeDescriptionMatches() {
    update(X, "UX-suunittelija", null);
    update(Y, "Muu työ", "Haemme UX-osaajaa ja suunnittelija-asiantuntijaa");
    update(Z, "Suunnittelija, UX", null);
    entityManager
        .getEntityManager()
        .createNativeQuery("UPDATE tyomahdollisuus SET aktiivinen = TRUE WHERE id = ?1")
        .setParameter(1, Z)
        .executeUpdate();

    assertThat(search("UX suunnittelija")).containsSubsequence(Z, X, Y);
  }

  @Test
  void shouldRankMatchesWithMissingDescriptionLast() {
    update(X, "UX/UI-suunnittelija", null);
    update(Y, "UX-suunnittelija", "Kuvaus");

    assertThat(search("UX suunnittelija")).containsSubsequence(Y, X);
  }

  private List<UUID> search(String query) {
    return searchService.search(Kieli.FI, query).stream().map(MahdollisuusDto::id).toList();
  }

  private void update(UUID id, String otsikko, String kuvaus) {
    entityManager
        .getEntityManager()
        .createNativeQuery(
            "UPDATE tyomahdollisuus_kaannos SET otsikko = ?1, kuvaus = ?2"
                + " WHERE tyomahdollisuus_id = ?3 AND kaannos_key = 'FI'")
        .setParameter(1, otsikko)
        .setParameter(2, kuvaus)
        .setParameter(3, id)
        .executeUpdate();
  }
}
