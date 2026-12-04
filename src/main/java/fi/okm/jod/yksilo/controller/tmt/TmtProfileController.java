/*
 * Copyright (c) 2025 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.controller.tmt;

import fi.okm.jod.yksilo.config.feature.Feature;
import fi.okm.jod.yksilo.config.feature.FeatureRequired;
import fi.okm.jod.yksilo.config.logging.LogMarker;
import fi.okm.jod.yksilo.domain.JodUser;
import fi.okm.jod.yksilo.dto.profiili.TmtExportDto;
import fi.okm.jod.yksilo.dto.profiili.TmtImportDto;
import fi.okm.jod.yksilo.service.tmt.TmtExportService;
import fi.okm.jod.yksilo.service.tmt.TmtImportService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.client.ClientAuthorizationRequiredException;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@Tag(name = "/api/integraatiot/tmt")
@Slf4j
@ConditionalOnProperty(name = "jod.tmt.enabled", havingValue = "true")
@PreAuthorize("hasRole(T(fi.okm.jod.yksilo.config.JodRole).FULL_USER.name())")
public class TmtProfileController {

  private final TmtExportService exportService;
  private final TmtImportService importService;
  private final OAuth2AuthorizedClientRepository authorizedClientRepository;

  @PostMapping("/api/integraatiot/tmt/vienti")
  @FeatureRequired(Feature.TMT_INTEGRATION)
  TmtExportDto export(
      @AuthenticationPrincipal JodUser user,
      Authentication authentication,
      HttpServletRequest request,
      HttpServletResponse response) {
    var accessToken = takeAccessToken("tmt-vienti", authentication, request, response);
    return exportService.export(user, accessToken);
  }

  @PostMapping("/api/integraatiot/tmt/haku")
  @FeatureRequired(Feature.TMT_INTEGRATION)
  TmtImportDto importProfile(
      @AuthenticationPrincipal JodUser user,
      Authentication authentication,
      HttpServletRequest request,
      HttpServletResponse response) {
    var accessToken = takeAccessToken("tmt-haku", authentication, request, response);
    return importService.importProfile(user, accessToken);
  }

  /** The authorization is single-use; a new export or import needs a new one. */
  private OAuth2AccessToken takeAccessToken(
      String registrationId,
      Authentication authentication,
      HttpServletRequest request,
      HttpServletResponse response) {
    OAuth2AuthorizedClient authorizedClient =
        authorizedClientRepository.loadAuthorizedClient(registrationId, authentication, request);
    if (authorizedClient == null) {
      log.atWarn().addMarker(LogMarker.AUDIT).log("TMT {} not authorized", registrationId);
      throw new ClientAuthorizationRequiredException(registrationId);
    }
    authorizedClientRepository.removeAuthorizedClient(
        registrationId, authentication, request, response);
    return authorizedClient.getAccessToken();
  }
}
