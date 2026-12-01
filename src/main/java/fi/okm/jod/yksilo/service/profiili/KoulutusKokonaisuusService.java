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
import fi.okm.jod.yksilo.dto.profiili.KoulutusKokonaisuusDto;
import fi.okm.jod.yksilo.dto.profiili.KoulutusKokonaisuusUpdateDto;
import fi.okm.jod.yksilo.entity.KoulutusKokonaisuus;
import fi.okm.jod.yksilo.repository.KoulutusKokonaisuusRepository;
import fi.okm.jod.yksilo.repository.YksiloRepository;
import fi.okm.jod.yksilo.service.NotFoundException;
import fi.okm.jod.yksilo.service.ServiceException;
import fi.okm.jod.yksilo.service.ServiceValidationException;
import fi.okm.jod.yksilo.service.profiili.ProfileLimitException.ProfileItem;
import fi.okm.jod.yksilo.validation.Limits;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.SequencedSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class KoulutusKokonaisuusService {

  private final YksiloRepository yksilot;
  private final KoulutusKokonaisuusRepository kokonaisuudet;
  private final KoulutusService koulutusService;

  @Transactional(readOnly = true)
  public List<KoulutusKokonaisuusDto> findAll(JodUser user) {
    return kokonaisuudet.findByYksiloId(user.getId()).stream()
        .map(Mapper::mapKoulutusKokonaisuus)
        .toList();
  }

  public UUID add(JodUser user, KoulutusKokonaisuusDto dto) {
    // TODO: Refactor tuontiLahde from user-controlled to system-controlled
    return add(user, Set.of(dto)).getFirst();
  }

  /** Adds educations given by the user; a koulutuskoodi is ignored. */
  public SequencedSet<UUID> add(JodUser user, Set<KoulutusKokonaisuusDto> dtos) {
    return addEntities(user, dtos, false);
  }

  /** Adds educations read from a trusted source (Koski, TMT), keeping their koulutuskoodi. */
  public SequencedSet<UUID> addFromImport(JodUser user, Set<KoulutusKokonaisuusDto> dtos) {
    return addEntities(user, dtos, true);
  }

  private SequencedSet<UUID> addEntities(
      JodUser user, Set<KoulutusKokonaisuusDto> dtos, boolean trusted) {
    var yksilo = yksilot.getReferenceById(user.getId());
    if (kokonaisuudet.countByYksilo(yksilo) + dtos.size() > Limits.KOULUTUSKOKONAISUUS) {
      throw new ServiceValidationException("Too many KoulutusKokonaisuus");
    }

    var count =
        dtos.stream()
            .map(k -> k.koulutukset() == null ? 0 : k.koulutukset().size())
            .reduce(0, Integer::sum);

    if (koulutusService.countBy(yksilo) + count > Limits.KOULUTUS) {
      throw new ProfileLimitException(ProfileItem.KOULUTUS);
    }

    return dtos.stream()
        .map(
            dto -> {
              var entity = new KoulutusKokonaisuus(yksilo, dto.nimi());
              entity.setTuontiLahde(dto.tuontiLahde());
              entity = kokonaisuudet.save(entity);
              for (var koulutus : dto.koulutukset()) {
                var koulutuskoodi = trusted ? koulutus.koulutuskoodi() : null;
                entity.getKoulutukset().add(koulutusService.add(entity, koulutus, koulutuskoodi));
              }
              return entity.getId();
            })
        .collect(Collectors.toCollection(LinkedHashSet::new));
  }

  @Transactional(readOnly = true)
  public KoulutusKokonaisuusDto get(JodUser user, UUID id) {
    return kokonaisuudet
        .findByYksiloIdAndId(user.getId(), id)
        .map(Mapper::mapKoulutusKokonaisuus)
        .orElseThrow(KoulutusKokonaisuusService::notFound);
  }

  public void update(JodUser user, KoulutusKokonaisuusUpdateDto dto) {
    var entity =
        kokonaisuudet
            .findByYksiloIdAndId(user.getId(), dto.id())
            .orElseThrow(KoulutusKokonaisuusService::notFound);
    entity.setNimi(dto.nimi());
    entity.setTuontiLahde(null);
    kokonaisuudet.save(entity);
  }

  public void delete(JodUser user, UUID id) {
    var kokonaisuus =
        kokonaisuudet
            .findByYksiloIdAndId(user.getId(), id)
            .orElseThrow(KoulutusKokonaisuusService::notFound);
    for (var koulutus : kokonaisuus.getKoulutukset()) {
      koulutusService.delete(koulutus);
    }
    kokonaisuudet.delete(kokonaisuus);
  }

  private static ServiceException notFound() {
    return new NotFoundException("KoulutusKokonaisuus not found");
  }
}
