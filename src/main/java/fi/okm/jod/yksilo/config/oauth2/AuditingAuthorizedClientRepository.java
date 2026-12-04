/*
 * Copyright (c) 2025 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.config.oauth2;

import fi.okm.jod.yksilo.config.logging.LogMarker;
import fi.okm.jod.yksilo.domain.JodUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;

/** Audit logs the authorizations completed by the OAuth2 authorization code grant. */
@Slf4j
@RequiredArgsConstructor
final class AuditingAuthorizedClientRepository implements OAuth2AuthorizedClientRepository {
  private final OAuth2AuthorizedClientRepository delegate;

  @Override
  public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(
      String clientRegistrationId, Authentication principal, HttpServletRequest request) {
    return delegate.loadAuthorizedClient(clientRegistrationId, principal, request);
  }

  @Override
  public void saveAuthorizedClient(
      OAuth2AuthorizedClient authorizedClient,
      Authentication principal,
      HttpServletRequest request,
      HttpServletResponse response) {
    delegate.saveAuthorizedClient(authorizedClient, principal, request, response);
    if (principal.getPrincipal() instanceof JodUser user) {
      log.atInfo()
          .addMarker(LogMarker.AUDIT)
          .addKeyValue("userId", user.getId())
          .log(
              "User {} authorized {}",
              user.getId(),
              authorizedClient.getClientRegistration().getRegistrationId());
    }
  }

  @Override
  public void removeAuthorizedClient(
      String clientRegistrationId,
      Authentication principal,
      HttpServletRequest request,
      HttpServletResponse response) {
    delegate.removeAuthorizedClient(clientRegistrationId, principal, request, response);
  }
}
