/*
 * Copyright (c) 2024 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.service.profiili;

import fi.okm.jod.yksilo.domain.JodUser;
import fi.okm.jod.yksilo.dto.profiili.KoulutusDto;
import fi.okm.jod.yksilo.entity.Koulutus;
import fi.okm.jod.yksilo.entity.KoulutusKokonaisuus;
import fi.okm.jod.yksilo.entity.Yksilo;
import fi.okm.jod.yksilo.repository.KoulutusKokonaisuusRepository;
import fi.okm.jod.yksilo.repository.KoulutusRepository;
import fi.okm.jod.yksilo.service.NotFoundException;
import fi.okm.jod.yksilo.service.profiili.ProfileLimitException.ProfileItem;
import fi.okm.jod.yksilo.validation.Limits;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class KoulutusService {
  private final KoulutusKokonaisuusRepository kokonaisuudet;
  private final KoulutusRepository koulutukset;
  private final YksilonOsaaminenService osaamiset;

  @Transactional(readOnly = true)
  public List<KoulutusDto> findAll(JodUser user, UUID kokonaisuusId) {
    return koulutukset
        .findByKokonaisuusYksiloIdAndKokonaisuusId(user.getId(), kokonaisuusId)
        .stream()
        .map(Mapper::mapKoulutus)
        .toList();
  }

  public UUID add(JodUser user, UUID kokonaisuusId, KoulutusDto dto) {
    var kokonaisuus =
        kokonaisuudet
            .findByYksiloIdAndId(user.getId(), kokonaisuusId)
            .orElseThrow(KoulutusService::notFound);

    if (koulutukset.countByKokonaisuusYksilo(kokonaisuus.getYksilo()) >= Limits.KOULUTUS) {
      throw new ProfileLimitException(ProfileItem.KOULUTUS);
    }

    kokonaisuus.setTuontiLahde(null);
    return add(kokonaisuus, dto, null).getId();
  }

  @Transactional(readOnly = true)
  public KoulutusDto get(JodUser user, UUID kokonaisuusId, UUID id) {
    return koulutukset
        .findByKokonaisuusYksiloIdAndKokonaisuusIdAndId(user.getId(), kokonaisuusId, id)
        .map(Mapper::mapKoulutus)
        .orElseThrow(KoulutusService::notFound);
  }

  @Transactional(readOnly = true)
  public Map<UUID, KoulutusDto> findAllByIds(JodUser user, Set<UUID> ids) {
    return koulutukset.findByKokonaisuusYksiloIdAndIdIn(user.getId(), ids).stream()
        .collect(Collectors.toMap(Koulutus::getId, Mapper::mapKoulutus));
  }

  public void update(JodUser user, UUID kokonaisuus, KoulutusDto dto) {
    var entity =
        koulutukset
            .findByKokonaisuusYksiloIdAndKokonaisuusIdAndId(user.getId(), kokonaisuus, dto.id())
            .orElseThrow(KoulutusService::notFound);
    update(entity, dto);
  }

  public void delete(JodUser user, UUID kokonaisuusId, UUID id) {
    var koulutus =
        koulutukset
            .findByKokonaisuusYksiloIdAndKokonaisuusIdAndId(user.getId(), kokonaisuusId, id)
            .orElseThrow(KoulutusService::notFound);
    delete(koulutus);
    kokonaisuudet.deleteEmpty(user.getId(), kokonaisuusId);
  }

  int countBy(Yksilo yksilo) {
    return koulutukset.countByKokonaisuusYksilo(yksilo);
  }

  /**
   * The koulutuskoodi is given separately, since it is accepted only from a trusted source, never
   * from the user.
   */
  Koulutus add(KoulutusKokonaisuus kokonaisuus, KoulutusDto dto, String koulutuskoodi) {
    var entity = new Koulutus(kokonaisuus);
    entity.setNimi(dto.nimi());
    entity.setKuvaus(dto.kuvaus());
    entity.setAlkuPvm(dto.alkuPvm());
    entity.setLoppuPvm(dto.loppuPvm());
    entity.setKoulutuskoodi(koulutuskoodi);
    entity = koulutukset.save(entity);
    if (dto.osaamiset() != null) {
      osaamiset.addLahteenOsaamiset(entity, osaamiset.getOsaamiset(dto.osaamiset()));
    }
    return entity;
  }

  void update(Koulutus entity, KoulutusDto dto) {
    // An import vouches for the name and dates, not for the description or skills.
    if (!Objects.equals(entity.getNimi(), dto.nimi())
        || !Objects.equals(entity.getAlkuPvm(), dto.alkuPvm())
        || !Objects.equals(entity.getLoppuPvm(), dto.loppuPvm())) {
      entity.getKokonaisuus().setTuontiLahde(null);
      entity.setKoulutuskoodi(null);
    }
    entity.setNimi(dto.nimi());
    entity.setKuvaus(dto.kuvaus());
    entity.setAlkuPvm(dto.alkuPvm());
    entity.setLoppuPvm(dto.loppuPvm());
    koulutukset.save(entity);
    if (dto.osaamiset() != null) {
      osaamiset.updateLahteenOsaamiset(entity, osaamiset.getOsaamiset(dto.osaamiset()));
    }
  }

  void delete(Koulutus koulutus) {
    koulutus.getKokonaisuus().setTuontiLahde(null);
    osaamiset.deleteAll(koulutus.getOsaamiset());
    koulutukset.delete(koulutus);
  }

  static NotFoundException notFound() {
    return new NotFoundException("Not found");
  }
}
