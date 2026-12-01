/*
 * Copyright (c) 2025 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.service.tmt;

import static fi.okm.jod.yksilo.service.tmt.TmtApiConstants.KOULUTUS_TILA_ALKAMASSA_TAI_JATKUU;
import static fi.okm.jod.yksilo.service.tmt.TmtApiConstants.KOULUTUS_TILA_KESKEYTYNYT;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import fi.okm.jod.yksilo.domain.Kieli;
import fi.okm.jod.yksilo.domain.LocalizedString;
import fi.okm.jod.yksilo.domain.TuontiLahde;
import fi.okm.jod.yksilo.dto.profiili.KoulutusDto;
import fi.okm.jod.yksilo.dto.profiili.KoulutusKokonaisuusDto;
import fi.okm.jod.yksilo.dto.profiili.TeemaDto;
import fi.okm.jod.yksilo.dto.profiili.ToimenkuvaDto;
import fi.okm.jod.yksilo.dto.profiili.ToimintoDto;
import fi.okm.jod.yksilo.dto.profiili.TyopaikkaDto;
import fi.okm.jod.yksilo.dto.validationgroup.Add;
import fi.okm.jod.yksilo.entity.koodisto.Koulutuskoodi;
import fi.okm.jod.yksilo.external.tmt.model.DescriptionItemExternalGet;
import fi.okm.jod.yksilo.external.tmt.model.EducationDtoExternalGet;
import fi.okm.jod.yksilo.external.tmt.model.EducationIntervalItemExternalGet;
import fi.okm.jod.yksilo.external.tmt.model.EmploymentDtoExternalGet;
import fi.okm.jod.yksilo.external.tmt.model.FullProfileDtoExternalGet;
import fi.okm.jod.yksilo.external.tmt.model.IntervalItemExternalGet;
import fi.okm.jod.yksilo.external.tmt.model.ProjectDtoExternalGet;
import fi.okm.jod.yksilo.repository.koodisto.KoulutuskoodiRepository;
import fi.okm.jod.yksilo.service.OsaaminenService;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.net.URI;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "jod.tmt.enabled", havingValue = "true")
@RequiredArgsConstructor
@Slf4j
@SuppressFBWarnings(
    value = "NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE",
    justification = "false positive")
class TmtImportMapper {

  private final Validator validator;
  private final OsaaminenService osaaminenService;
  private final KoulutuskoodiRepository koulutuskoodit;

  record ImportDto(
      Set<TyopaikkaDto> tyopaikat,
      Set<KoulutusKokonaisuusDto> koulutuskokonaisuudet,
      Set<TeemaDto> teemat) {}

  ImportDto map(FullProfileDtoExternalGet profile) {
    if (profile == null) {
      return new ImportDto(Set.of(), Set.of(), Set.of());
    }

    var violations = new HashSet<ConstraintViolation<?>>();

    var tyopaikat =
        profile.getEmployments() == null
            ? Set.<TyopaikkaDto>of()
            : profile.getEmployments().stream()
                .map(
                    employment ->
                        new TyopaikkaDto(
                            null,
                            asLocalizedString(employment.getEmployer()),
                            TuontiLahde.TMT_TUONTI,
                            Set.of(mapToToimenkuva(employment))))
                .filter(it -> !violations.addAll(validator.validate(it, Add.class)))
                .collect(Collectors.toSet());

    var koulutuskokonaisuudet =
        profile.getEducations() == null
            ? Set.<KoulutusKokonaisuusDto>of()
            : profile.getEducations().stream()
                .map(
                    education -> {
                      var institutionName = asLocalizedString(education.getDegreeInstitution());
                      var koulutus = mapToKoulutus(education);
                      return new KoulutusKokonaisuusDto(
                          null, institutionName, TuontiLahde.TMT_TUONTI, Set.of(koulutus));
                    })
                .filter(it -> !violations.addAll(validator.validate(it, Add.class)))
                .collect(Collectors.toSet());

    var teemat =
        profile.getProjects() == null
            ? Set.<TeemaDto>of()
            : profile.getProjects().stream()
                .map(this::mapToTeema)
                .filter(it -> !violations.addAll(validator.validate(it, Add.class)))
                .collect(Collectors.toSet());

    if (!violations.isEmpty()) {
      log.atWarn()
          .addKeyValue(
              "validationErrors",
              violations.stream()
                  .map(cv -> cv == null ? "null" : cv.getPropertyPath() + ": " + cv.getMessage())
                  .toList())
          .log("TMT import had validation errors, invalid items ignored");
    }

    return new ImportDto(tyopaikat, koulutuskokonaisuudet, teemat);
  }

  @SuppressWarnings("java:S2637")
  // return value may be invalid, caller will validate
  private ToimenkuvaDto mapToToimenkuva(EmploymentDtoExternalGet employment) {
    var nimi = asLocalizedString(employment.getTitle());
    var kuvaus = extractDescription(employment.getDescription());
    var osaamiset = extractSkills(employment.getDescription());
    var alkuPvm = extractStartDate(employment.getInterval());
    var loppuPvm = extractEndDate(employment.getInterval());

    return new ToimenkuvaDto(null, nimi, kuvaus, alkuPvm, loppuPvm, osaamiset);
  }

  private KoulutusDto mapToKoulutus(EducationDtoExternalGet education) {

    var nimi = asLocalizedString(education.getCustomDegreeName());

    var koulutuskoodi = education.getDegreeCode();
    if (koulutuskoodi != null && !KOULUTUSKOODI.matcher(koulutuskoodi).matches()) {
      koulutuskoodi = null;
    }
    if (nimi == null && koulutuskoodi != null) {
      nimi = koulutuskoodit.findByKoodi(koulutuskoodi).map(Koulutuskoodi::getNimi).orElse(null);
    }

    var kuvaus = extractDescription(education.getDescription());
    var osaamiset = extractSkills(education.getDescription());
    var alkuPvm = extractEducationStartDate(education.getInterval());
    var loppuPvm = extractEducationEndDate(education.getInterval());

    return KoulutusDto.builder()
        .id(null)
        .nimi(nimi)
        .kuvaus(kuvaus)
        .alkuPvm(alkuPvm)
        .loppuPvm(loppuPvm)
        .osaamiset(osaamiset)
        .koulutuskoodi(koulutuskoodi)
        .build();
  }

  @SuppressWarnings("java:S2637")
  // return value may be invalid, caller will validate
  private TeemaDto mapToTeema(ProjectDtoExternalGet project) {
    var nimi = asLocalizedString(project.getTitle());
    var kuvaus = extractDescription(project.getDescription());
    var osaamiset = extractSkills(project.getDescription());
    var alkuPvm = extractStartDate(project.getInterval());
    var loppuPvm = extractEndDate(project.getInterval());

    var toiminto = new ToimintoDto(null, nimi, kuvaus, alkuPvm, loppuPvm, osaamiset);
    return new TeemaDto(null, nimi, TuontiLahde.TMT_TUONTI, Set.of(toiminto));
  }

  private LocalizedString extractDescription(DescriptionItemExternalGet description) {
    if (description != null && description.getDescription() != null) {
      return asLocalizedString(description.getDescription());
    }
    return null;
  }

  private Set<URI> extractSkills(DescriptionItemExternalGet description) {
    if (description != null && description.getSkills() != null) {
      var uris = osaaminenService.getAll().keySet();
      return description.getSkills().stream()
          .filter(it -> it.getUri() != null)
          .map(it -> URI.create(it.getUri()))
          .filter(
              it -> {
                if (!uris.contains(it)) {
                  log.debug("Ignoring unknown osaaminen URI from TMT: {}", it);
                  return false;
                }
                return true;
              })
          .collect(Collectors.toSet());
    }
    return Set.of();
  }

  private static LocalDate extractStartDate(IntervalItemExternalGet interval) {
    return interval == null ? null : interval.getStartDate();
  }

  private static LocalDate extractEndDate(IntervalItemExternalGet interval) {
    if (interval != null) {
      return Boolean.TRUE.equals(interval.getOngoing()) ? null : interval.getEndDate();
    }
    return null;
  }

  private static LocalDate extractEducationStartDate(EducationIntervalItemExternalGet interval) {
    return interval == null ? null : interval.getStartDate();
  }

  private static LocalDate extractEducationEndDate(EducationIntervalItemExternalGet interval) {
    if (interval != null && interval.getStatusCode() != null) {
      return switch (interval.getStatusCode()) {
        case KOULUTUS_TILA_ALKAMASSA_TAI_JATKUU -> null;
        case KOULUTUS_TILA_KESKEYTYNYT -> interval.getAbortedDate();
        default -> interval.getEndDate();
      };
    }
    return null;
  }

  /** Statistics Finland education code, e.g. 772101. */
  private static final Pattern KOULUTUSKOODI = Pattern.compile("[0-9]{6}");

  private static final Map<String, Kieli> languageCodes =
      Arrays.stream(Kieli.values())
          .collect(Collectors.toUnmodifiableMap(Kieli::toString, Function.identity()));

  // Converts a map (lang, string) to LocalizedString, ignoring unsupported languages
  private static LocalizedString asLocalizedString(Object str) {
    if (str == null) {
      return null;
    }
    if (str instanceof Map<?, ?> map) {
      return LocalizedString.fromJsonNormalized(
          map.entrySet().stream()
              .filter(
                  e ->
                      e.getKey() instanceof String key
                          && e.getValue() instanceof String
                          && languageCodes.containsKey(key))
              .collect(
                  Collectors.toMap(
                      e -> languageCodes.get(e.getKey()), e -> e.getValue().toString())));
    }
    throw new TmtImportException("Unexpected type for a localized string");
  }
}
