/*
 * Copyright (c) 2026 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.controller;

import fi.okm.jod.yksilo.domain.Kieli;
import fi.okm.jod.yksilo.dto.MahdollisuusDto;
import fi.okm.jod.yksilo.service.ehdotus.MahdollisuudetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Collection;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/api/mahdollisuudet/aktiiviset")
@RequiredArgsConstructor
@Tag(name = "mahdollisuudet/aktiiviset", description = "Active mahdollisuudet API")
public class MahdollisuudetAktiivisetController {
  private final MahdollisuudetService mahdollisuudetService;

  @GetMapping
  @Operation(
      summary = "Get the active työmahdollisuudet and koulutusmahdollisuudet",
      description =
          "Returns every active opportunity. An opportunity has the same id in every language.")
  public ResponseEntity<Collection<MahdollisuusDto>> findActive() {
    return ResponseEntity.ok()
        .cacheControl(
            CacheControl.maxAge(1, TimeUnit.MINUTES).sMaxAge(1, TimeUnit.HOURS).cachePublic())
        .body(
            mahdollisuudetService
                .fetchTyoAndKoulutusMahdollisuusIdsWithTypes(Sort.Direction.ASC, Kieli.FI)
                .values());
  }
}
