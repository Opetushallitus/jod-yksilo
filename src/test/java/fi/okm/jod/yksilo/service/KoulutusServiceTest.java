/*
 * Copyright (c) 2024 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.service;

import static fi.okm.jod.yksilo.testutil.LocalizedStrings.ls;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

import fi.okm.jod.yksilo.domain.Kieli;
import fi.okm.jod.yksilo.domain.LocalizedString;
import fi.okm.jod.yksilo.domain.TuontiLahde;
import fi.okm.jod.yksilo.dto.profiili.KoulutusDto;
import fi.okm.jod.yksilo.dto.profiili.KoulutusDto.KoulutusDtoBuilder;
import fi.okm.jod.yksilo.dto.profiili.KoulutusKokonaisuusDto;
import fi.okm.jod.yksilo.entity.KoulutusKokonaisuus;
import fi.okm.jod.yksilo.entity.Yksilo;
import fi.okm.jod.yksilo.service.profiili.KoulutusKokonaisuusService;
import fi.okm.jod.yksilo.service.profiili.KoulutusService;
import fi.okm.jod.yksilo.service.profiili.YksilonOsaaminenService;
import java.net.URI;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

@Import({KoulutusService.class, KoulutusKokonaisuusService.class, YksilonOsaaminenService.class})
class KoulutusServiceTest extends AbstractServiceTest {

  @Autowired KoulutusService service;
  @Autowired KoulutusKokonaisuusService kokonaisuusService;
  private UUID kokonaisuusId;

  @BeforeEach
  void setUp() {
    var kokonaisuus =
        new KoulutusKokonaisuus(
            entityManager.find(Yksilo.class, user.getId()),
            new LocalizedString(Map.of(Kieli.FI, "Testi")));
    this.kokonaisuusId = entityManager.persist(kokonaisuus).getId();
    entityManager.flush();
  }

  @Test
  void shouldAddKoulutus() {
    assertDoesNotThrow(
        () -> {
          service.add(
              user,
              kokonaisuusId,
              new KoulutusDto(
                  null,
                  ls(Kieli.FI, "nimi", Kieli.SV, "namn"),
                  null,
                  LocalDate.of(2021, 1, 1),
                  LocalDate.of(2021, 12, 31),
                  Set.of(URI.create("urn:osaaminen:1"))));
          entityManager.flush();
          entityManager.clear();

          var result = service.findAll(user, kokonaisuusId);
          assertEquals(1, result.size());
        });
  }

  @Test
  void shouldUpdateKoulutus() {
    assertDoesNotThrow(
        () -> {
          var id =
              service.add(
                  user,
                  kokonaisuusId,
                  new KoulutusDto(
                      null,
                      ls(Kieli.FI, "nimi", Kieli.SV, "namn"),
                      null,
                      LocalDate.of(2021, 1, 1),
                      null,
                      Set.of(URI.create("urn:osaaminen:1"), URI.create("urn:osaaminen:2"))));
          entityManager.flush();
          entityManager.clear();

          var updated =
              Set.of(
                  URI.create("urn:osaaminen:2"),
                  URI.create("urn:osaaminen:6"),
                  URI.create("urn:osaaminen:5"),
                  URI.create("urn:osaaminen:4"));
          service.update(
              user,
              kokonaisuusId,
              new KoulutusDto(
                  id,
                  ls(Kieli.FI, "nimi", Kieli.SV, "namn"),
                  null,
                  LocalDate.of(2021, 1, 1),
                  LocalDate.of(2021, 12, 31),
                  updated));
          entityManager.flush();
          entityManager.clear();

          var result = service.get(user, kokonaisuusId, id);
          assertEquals(updated, result.osaamiset());
        });
  }

  @Test
  void shouldDeleteEmptyKoulutusKokonaisuus() {
    var id =
        service.add(
            user,
            kokonaisuusId,
            new KoulutusDto(
                null,
                ls(Kieli.FI, "nimi", Kieli.SV, "namn"),
                null,
                LocalDate.of(2021, 1, 1),
                null,
                Set.of(URI.create("urn:osaaminen:1"), URI.create("urn:osaaminen:2"))));
    simulateCommit();
    service.delete(user, kokonaisuusId, id);
    simulateCommit();
    assertNull(entityManager.find(KoulutusKokonaisuus.class, kokonaisuusId));
  }

  @Test
  void shouldKeepNotEmptyKoulutusKokonaisuus() {
    service.add(
        user,
        kokonaisuusId,
        new KoulutusDto(
            null,
            ls(Kieli.FI, "nimi1", Kieli.SV, "namn"),
            null,
            LocalDate.of(2021, 1, 1),
            null,
            Set.of(URI.create("urn:osaaminen:1"), URI.create("urn:osaaminen:2"))));

    var id =
        service.add(
            user,
            kokonaisuusId,
            new KoulutusDto(
                null,
                ls(Kieli.FI, "nimi", Kieli.SV, "namn"),
                null,
                LocalDate.of(2021, 1, 1),
                null,
                Set.of(URI.create("urn:osaaminen:1"), URI.create("urn:osaaminen:2"))));
    simulateCommit();
    service.delete(user, kokonaisuusId, id);
    simulateCommit();
    assertNotNull(entityManager.find(KoulutusKokonaisuus.class, kokonaisuusId));
  }

  @Nested
  class EditingAnImportedKoulutus {
    private static final URI SKILL = URI.create("urn:osaaminen:1");
    private static final URI OTHER_SKILL = URI.create("urn:osaaminen:2");

    private UUID importedId;
    private KoulutusDto imported;

    @BeforeEach
    void importKoulutus() {
      var koulutus =
          KoulutusDto.builder()
              .nimi(ls(Kieli.FI, "Lääketieteen lisensiaatti"))
              .alkuPvm(LocalDate.of(2018, 8, 1))
              .loppuPvm(LocalDate.of(2026, 7, 31))
              .osaamiset(Set.of(SKILL))
              .koulutuskoodi("772101")
              .build();
      importedId =
          kokonaisuusService
              .addFromImport(
                  user,
                  Set.of(
                      new KoulutusKokonaisuusDto(
                          null,
                          ls(Kieli.FI, "Yliopisto"),
                          TuontiLahde.KOSKI_TUONTI,
                          Set.of(koulutus))))
              .getFirst();
      simulateCommit();
      imported = kokonaisuusService.get(user, importedId).koulutukset().iterator().next();
    }

    @Test
    void shouldStayImported_whenOnlyDescriptionAndSkillsChange() {
      edit(b -> b.kuvaus(ls(Kieli.FI, "Oma kuvaus")).osaamiset(Set.of(OTHER_SKILL)));

      var kokonaisuus = kokonaisuusService.get(user, importedId);
      assertEquals(TuontiLahde.KOSKI_TUONTI, kokonaisuus.tuontiLahde());
      assertEquals("772101", kokonaisuus.koulutukset().iterator().next().koulutuskoodi());
    }

    @ParameterizedTest
    @MethodSource("authoritativeEdits")
    void shouldNoLongerBeImported_whenNameOrDatesChange(UnaryOperator<KoulutusDtoBuilder> edit) {
      edit(edit);

      var kokonaisuus = kokonaisuusService.get(user, importedId);
      assertNull(kokonaisuus.tuontiLahde());
      assertNull(kokonaisuus.koulutukset().iterator().next().koulutuskoodi());
    }

    static Stream<Arguments> authoritativeEdits() {
      return Stream.of(
          argumentSet(
              "name", (UnaryOperator<KoulutusDtoBuilder>) b -> b.nimi(ls(Kieli.FI, "Lääkäri"))),
          argumentSet(
              "start date",
              (UnaryOperator<KoulutusDtoBuilder>) b -> b.alkuPvm(LocalDate.of(2018, 9, 1))),
          argumentSet("end date", (UnaryOperator<KoulutusDtoBuilder>) b -> b.loppuPvm(null)));
    }

    /** Saves the imported koulutus with the given changes, as the user would. */
    private void edit(UnaryOperator<KoulutusDtoBuilder> changes) {
      var unchanged =
          KoulutusDto.builder()
              .id(imported.id())
              .nimi(imported.nimi())
              .kuvaus(imported.kuvaus())
              .alkuPvm(imported.alkuPvm())
              .loppuPvm(imported.loppuPvm())
              .osaamiset(imported.osaamiset());
      service.update(user, importedId, changes.apply(unchanged).build());
      simulateCommit();
    }
  }
}
