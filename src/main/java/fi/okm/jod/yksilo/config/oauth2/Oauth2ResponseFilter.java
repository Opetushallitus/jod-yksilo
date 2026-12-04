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
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Redirects the authorization responses that the OAuth2 authorization code grant filter did not
 * complete to the frontend callback: its own error redirects, and responses not matching the
 * pending authorization request (e.g. a stale state after the user started another authorization in
 * another tab). These never count as authorized.
 */
@Slf4j
final class Oauth2ResponseFilter extends OncePerRequestFilter {
  private final Oauth2Integration integration;
  private final RequestMatcher responseMatcher;

  Oauth2ResponseFilter(Oauth2Integration integration) {
    this.integration = integration;
    this.responseMatcher =
        PathPatternRequestMatcher.withDefaults()
            .matcher("/oauth2/response/" + integration.registrationId());
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !responseMatcher.matches(request);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
      throws IOException, ServletException {
    var registrationId = integration.registrationId();
    var error = request.getParameter(OAuth2ParameterNames.ERROR);
    Oauth2Integration.Result result;
    if ("access_denied".equalsIgnoreCase(error)) {
      var userId =
          SecurityContextHolder.getContext().getAuthentication() instanceof Authentication auth
                  && auth.getPrincipal() instanceof JodUser user
              ? user.getId()
              : null;
      log.atInfo()
          .addMarker(LogMarker.AUDIT)
          .addKeyValue("userId", userId)
          .log("User {} canceled {} authorization", userId, registrationId);
      result = integration.cancelled();
    } else if (error != null) {
      log.warn(
          "{} OAuth2 authorization failed. Error: {}, description: {}",
          registrationId,
          error,
          request.getParameter(OAuth2ParameterNames.ERROR_DESCRIPTION));
      result = integration.failed();
    } else {
      log.warn(
          "{} OAuth2 authorization response did not match a pending authorization request",
          registrationId);
      result = integration.failed();
    }
    response.setStatus(HttpServletResponse.SC_SEE_OTHER);
    response.setHeader(
        HttpHeaders.LOCATION, Oauth2CallbackRequestCache.takeCallback(request, result).toString());
  }
}
