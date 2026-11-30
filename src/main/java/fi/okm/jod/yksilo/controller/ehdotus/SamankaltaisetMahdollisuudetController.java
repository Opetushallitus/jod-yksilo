/*
 * Copyright (c) 2026 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.controller.ehdotus;

import fi.okm.jod.yksilo.domain.Kieli;
import fi.okm.jod.yksilo.domain.KoulutusmahdollisuusJakaumaTyyppi;
import fi.okm.jod.yksilo.domain.LocalizedString;
import fi.okm.jod.yksilo.domain.MahdollisuusTyyppi;
import fi.okm.jod.yksilo.domain.TyomahdollisuusJakaumaTyyppi;
import fi.okm.jod.yksilo.dto.JakaumaDto;
import fi.okm.jod.yksilo.service.KoulutusmahdollisuusService;
import fi.okm.jod.yksilo.service.TyomahdollisuusService;
import fi.okm.jod.yksilo.service.ehdotus.MahdollisuudetService;
import fi.okm.jod.yksilo.service.ehdotus.MahdollisuusEhdotusService;
import fi.okm.jod.yksilo.service.ehdotus.MahdollisuusEhdotusService.Request;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Finds opportunities similar to a given opportunity using the kohtaanto inference endpoint.
 *
 * <p>The suggestions are always searched in Finnish, so they are the same in all the languages of
 * the UI. The result depends only on the opportunity, never on the user or the language, so the
 * responses are cacheable in shared caches (CloudFront) by the path alone.
 */
@RestController
@Slf4j
class SamankaltaisetMahdollisuudetController {

  /** Language of the description, the inference endpoint and the opportunities used. */
  static final Kieli KIELI = Kieli.FI;

  static final int RESULTS_PER_TYPE = 6;

  static final Duration BROWSER_MAX_AGE = Duration.ofHours(1);

  /** The suggestions only change when the opportunity data or the kohtaanto model is updated. */
  static final Duration SHARED_MAX_AGE = Duration.ofDays(1);

  private final MahdollisuusEhdotusService mahdollisuusEhdotusService;
  private final MahdollisuudetService mahdollisuudetService;
  private final TyomahdollisuusService tyomahdollisuusService;
  private final KoulutusmahdollisuusService koulutusmahdollisuusService;

  SamankaltaisetMahdollisuudetController(
      MahdollisuusEhdotusService mahdollisuusEhdotusService,
      MahdollisuudetService mahdollisuudetService,
      TyomahdollisuusService tyomahdollisuusService,
      KoulutusmahdollisuusService koulutusmahdollisuusService) {
    this.mahdollisuusEhdotusService = mahdollisuusEhdotusService;
    this.mahdollisuudetService = mahdollisuudetService;
    this.tyomahdollisuusService = tyomahdollisuusService;
    this.koulutusmahdollisuusService = koulutusmahdollisuusService;
  }

  /**
   * A similar opportunity.
   *
   * @param id Opportunity ID
   * @param tyyppi Type of the opportunity
   * @param pisteet Similarity score (0-1), where 1 is the best match
   */
  public record SamankaltainenMahdollisuusDto(
      @NotNull UUID id, @NotNull MahdollisuusTyyppi tyyppi, @NotNull Double pisteet) {}

  @GetMapping("/api/tyomahdollisuudet/{id}/samankaltaiset")
  @Tag(name = "tyomahdollisuudet")
  @Operation(
      summary = "Get opportunities similar to the työmahdollisuus",
      description =
          """
          Returns the six best matching työmahdollisuudet and koulutusmahdollisuudet,
          työmahdollisuudet first, each type ordered by the score. The response is cacheable.
          """)
  public ResponseEntity<List<SamankaltainenMahdollisuusDto>> findSimilarToTyomahdollisuus(
      @PathVariable UUID id) {
    var tyomahdollisuus = tyomahdollisuusService.get(id);
    return respond(
        id,
        MahdollisuusTyyppi.TYOMAHDOLLISUUS,
        osaamiset(tyomahdollisuus.jakaumat().get(TyomahdollisuusJakaumaTyyppi.OSAAMINEN)),
        tyomahdollisuus.kuvaus());
  }

  @GetMapping("/api/koulutusmahdollisuudet/{id}/samankaltaiset")
  @Tag(name = "koulutusmahdollisuudet")
  @Operation(
      summary = "Get opportunities similar to the koulutusmahdollisuus",
      description =
          """
          Returns the six best matching koulutusmahdollisuudet and työmahdollisuudet,
          koulutusmahdollisuudet first, each type ordered by the score. The response is cacheable.
          """)
  public ResponseEntity<List<SamankaltainenMahdollisuusDto>> findSimilarToKoulutusmahdollisuus(
      @PathVariable UUID id) {
    var koulutusmahdollisuus = koulutusmahdollisuusService.get(id);
    return respond(
        id,
        MahdollisuusTyyppi.KOULUTUSMAHDOLLISUUS,
        osaamiset(koulutusmahdollisuus.jakaumat().get(KoulutusmahdollisuusJakaumaTyyppi.OSAAMINEN)),
        koulutusmahdollisuus.kuvaus());
  }

  private ResponseEntity<List<SamankaltainenMahdollisuusDto>> respond(
      UUID lahdeId, MahdollisuusTyyppi lahdeTyyppi, Set<URI> osaamiset, LocalizedString kuvaus) {
    log.info("Finding opportunities similar to {} {}", lahdeTyyppi, lahdeId);

    return ResponseEntity.ok()
        .cacheControl(CacheControl.maxAge(BROWSER_MAX_AGE).sMaxAge(SHARED_MAX_AGE).cachePublic())
        .body(findSimilar(lahdeId, lahdeTyyppi, osaamiset, kuvaus));
  }

  private List<SamankaltainenMahdollisuusDto> findSimilar(
      UUID lahdeId, MahdollisuusTyyppi lahdeTyyppi, Set<URI> osaamiset, LocalizedString kuvaus) {
    var suggestions =
        mahdollisuusEhdotusService.infer(
            KIELI,
            new Request.Data(
                mahdollisuusEhdotusService.knownOsaamiset(osaamiset),
                kuvaus.get(KIELI),
                1,
                Set.of(),
                null,
                0,
                0.5,
                0.5,
                Set.of()));

    var known =
        mahdollisuudetService.fetchTyoAndKoulutusMahdollisuusIdsWithTypes(
            Sort.Direction.ASC, KIELI);

    var ranked =
        suggestions.values().stream()
            .filter(s -> !s.id().equals(lahdeId) && known.containsKey(s.id()))
            .map(
                s ->
                    new SamankaltainenMahdollisuusDto(
                        s.id(), known.get(s.id()).tyyppi(), s.score()))
            .sorted(Comparator.comparingDouble(SamankaltainenMahdollisuusDto::pisteet).reversed())
            .toList();

    // The scores of the different types are not comparable, so the types are not mixed
    var orderedTypes =
        lahdeTyyppi == MahdollisuusTyyppi.TYOMAHDOLLISUUS
            ? List.of(MahdollisuusTyyppi.TYOMAHDOLLISUUS, MahdollisuusTyyppi.KOULUTUSMAHDOLLISUUS)
            : List.of(MahdollisuusTyyppi.KOULUTUSMAHDOLLISUUS, MahdollisuusTyyppi.TYOMAHDOLLISUUS);
    return orderedTypes.stream()
        .flatMap(
            tyyppi -> ranked.stream().filter(s -> s.tyyppi() == tyyppi).limit(RESULTS_PER_TYPE))
        .toList();
  }

  private static Set<URI> osaamiset(JakaumaDto jakauma) {
    return jakauma == null
        ? Set.of()
        : jakauma.arvot().stream().map(a -> URI.create(a.arvo())).collect(Collectors.toSet());
  }
}
