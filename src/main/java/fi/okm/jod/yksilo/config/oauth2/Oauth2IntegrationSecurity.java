/*
 * Copyright (c) 2025 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.config.oauth2;

import fi.okm.jod.yksilo.config.JodRole;
import fi.okm.jod.yksilo.config.RequireRoleFilter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.endpoint.OAuth2AccessTokenResponseClient;
import org.springframework.security.oauth2.client.endpoint.OAuth2AuthorizationCodeGrantRequest;
import org.springframework.security.oauth2.client.endpoint.RestClientAuthorizationCodeTokenResponseClient;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.web.client.RestClient;

/**
 * Security filter chain for an OAuth2 integration the frontend authorizes: {@code
 * /oauth2/authorization/{registrationId}?callback=...} starts the authorization, and the
 * authorization response at {@code /oauth2/response/{registrationId}} redirects back to the
 * callback with the result.
 */
@Slf4j
public final class Oauth2IntegrationSecurity {

  private Oauth2IntegrationSecurity() {}

  /** Configures the chain for the integration; the caller adds any provider specifics. */
  public static HttpSecurity configure(
      HttpSecurity http,
      Oauth2Integration integration,
      OAuth2AuthorizedClientRepository authorizedClientRepository,
      OAuth2AuthorizationRequestResolver authorizationRequestResolver,
      RestClient tokenRestClient) {
    var registrationId = integration.registrationId();
    return http.securityMatcher("/oauth2/*/" + registrationId)
        .requestCache(cache -> cache.requestCache(new Oauth2CallbackRequestCache(integration)))
        .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
        .oauth2Client(
            client ->
                client
                    .authorizedClientRepository(
                        new AuditingAuthorizedClientRepository(authorizedClientRepository))
                    .authorizationCodeGrant(
                        grant ->
                            grant
                                .authorizationRequestResolver(authorizationRequestResolver)
                                .accessTokenResponseClient(tokenResponseClient(tokenRestClient))))
        .addFilterBefore(
            new Oauth2CallbackFilter(registrationId),
            OAuth2AuthorizationRequestRedirectFilter.class)
        .addFilterBefore(new RequireRoleFilter(JodRole.FULL_USER), Oauth2CallbackFilter.class)
        .addFilterAfter(new Oauth2ResponseFilter(integration), AuthorizationFilter.class);
  }

  private static OAuth2AccessTokenResponseClient<OAuth2AuthorizationCodeGrantRequest>
      tokenResponseClient(RestClient restClient) {
    var responseClient = new RestClientAuthorizationCodeTokenResponseClient();
    responseClient.setRestClient(restClient);
    return request -> {
      try {
        return responseClient.getTokenResponse(request);
      } catch (OAuth2AuthorizationException ex) {
        // The error_description can contain personal data (e.g. oppija OID) and would end up in
        // the redirect URL, so log it here and pass on only the error code.
        log.warn(
            "{} OAuth2 token request failed: {}",
            request.getClientRegistration().getRegistrationId(),
            ex.getError());
        throw new OAuth2AuthorizationException(new OAuth2Error(ex.getError().getErrorCode()), ex);
      }
    };
  }
}
