/*
 * Copyright (c) 2024 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.dto.profiili;

import fi.okm.jod.yksilo.domain.LocalizedString;
import fi.okm.jod.yksilo.dto.validationgroup.Add;
import fi.okm.jod.yksilo.validation.FreeText;
import fi.okm.jod.yksilo.validation.PrintableString;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Null;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import lombok.Builder;

@Builder
public record KoulutusDto(
    @Null(groups = Add.class) UUID id,
    @NotEmpty @Size(max = 200) @PrintableString LocalizedString nimi,
    @Size(max = 10000) @FreeText LocalizedString kuvaus,
    LocalDate alkuPvm,
    LocalDate loppuPvm,
    @Size(max = 1000) Set<@NotNull URI> osaamiset,
    @Schema(
            accessMode = Schema.AccessMode.READ_ONLY,
            description = "Statistics Finland education code, set only by a Koski import")
        String koulutuskoodi)
    implements ValidInterval {

  public KoulutusDto(
      UUID id,
      LocalizedString nimi,
      LocalizedString kuvaus,
      LocalDate alkuPvm,
      LocalDate loppuPvm,
      Set<URI> osaamiset) {
    this(id, nimi, kuvaus, alkuPvm, loppuPvm, osaamiset, null);
  }
}
