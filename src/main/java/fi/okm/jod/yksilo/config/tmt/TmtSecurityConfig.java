/*
 * Copyright (c) 2024 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.config.tmt;

import fi.okm.jod.yksilo.config.oauth2.Oauth2Integration;
import fi.okm.jod.yksilo.config.oauth2.Oauth2IntegrationSecurity;
import fi.okm.jod.yksilo.domain.Kieli;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.http.client.ClientHttpRequestFactoryBuilder;
import org.springframework.boot.http.client.HttpClientSettings;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.converter.FormHttpMessageConverter;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.client.RestClient;

@Slf4j
@Configuration
@ConditionalOnProperty(value = "jod.tmt.enabled", havingValue = "true")
@RequiredArgsConstructor
public class TmtSecurityConfig {

  @Bean
  public SecurityFilterChain exportOauth2Config(
      HttpSecurity http,
      ClientRegistrationRepository repository,
      HttpSessionOAuth2AuthorizedClientRepository authorizedClientRepository,
      RestClient.Builder restClientBuilder,
      TmtConfiguration tmtConfiguration,
      HttpServletRequest request)
      throws Exception {
    log.info("Configuring TMT OAuth2 export integration...");

    return buildFilterChain(
        http,
        "tmt-vienti",
        repository,
        authorizedClientRepository,
        tmtExportOauth2RestClient(restClientBuilder, tmtConfiguration),
        () -> tmtConfiguration.getExportApi().authorizationPath(resolveLang(request)));
  }

  @Bean
  public SecurityFilterChain importOauth2Config(
      HttpSecurity http,
      ClientRegistrationRepository repository,
      HttpSessionOAuth2AuthorizedClientRepository authorizedClientRepository,
      RestClient.Builder builder,
      TmtConfiguration tmtConfiguration,
      HttpServletRequest request)
      throws Exception {
    log.info("Configuring TMT OAuth2 import integration...");

    return buildFilterChain(
        http,
        "tmt-haku",
        repository,
        authorizedClientRepository,
        tmtImportOauth2RestClient(builder, tmtConfiguration),
        () -> tmtConfiguration.getImportApi().authorizationPath(resolveLang(request)));
  }

  private SecurityFilterChain buildFilterChain(
      HttpSecurity http,
      String registrationId,
      ClientRegistrationRepository registrationRepository,
      HttpSessionOAuth2AuthorizedClientRepository authorizedClientRepository,
      RestClient restClient,
      Supplier<String> authorizationEndpoint) {
    var integration =
        new Oauth2Integration(
            registrationId,
            new Oauth2Integration.Result("authorized"),
            new Oauth2Integration.Result("error", "authorization_cancelled"),
            new Oauth2Integration.Result("error", "authorization_failed"));
    return Oauth2IntegrationSecurity.configure(
            http,
            integration,
            authorizedClientRepository,
            createAuthorizationRequestResolver(registrationRepository, authorizationEndpoint),
            restClient)
        .build();
  }

  @Bean(autowireCandidate = false)
  @RefreshScope
  RestClient tmtExportOauth2RestClient(RestClient.Builder builder, TmtConfiguration configuration) {
    return createRestClient(builder, configuration.getExportApi().kipaSubscriptionKey());
  }

  @Bean(autowireCandidate = false)
  @RefreshScope
  RestClient tmtImportOauth2RestClient(RestClient.Builder builder, TmtConfiguration configuration) {
    return createRestClient(builder, configuration.getImportApi().kipaSubscriptionKey());
  }

  private static RestClient createRestClient(RestClient.Builder builder, String subscriptionKey) {
    var requestFactory =
        ClientHttpRequestFactoryBuilder.jdk()
            .build(
                HttpClientSettings.defaults()
                    .withConnectTimeout(Duration.ofSeconds(5))
                    .withReadTimeout(Duration.ofSeconds(10)));
    var errorHandler = new OAuth2ErrorResponseErrorHandler();

    return builder
        .requestFactory(requestFactory)
        .defaultHeader("KIPA-Subscription-Key", subscriptionKey)
        .defaultStatusHandler(
            HttpStatusCode::isError,
            (request, response) ->
                errorHandler.handleError(request.getURI(), request.getMethod(), response))
        .configureMessageConverters(
            converters ->
                converters
                    .addCustomConverter(new OAuth2AccessTokenResponseHttpMessageConverter())
                    .addCustomConverter(new FormHttpMessageConverter()))
        .build();
  }

  private static DefaultOAuth2AuthorizationRequestResolver createAuthorizationRequestResolver(
      ClientRegistrationRepository repository, Supplier<String> authorizationPath) {
    var resolver =
        new DefaultOAuth2AuthorizationRequestResolver(
            repository,
            OAuth2AuthorizationRequestRedirectFilter.DEFAULT_AUTHORIZATION_REQUEST_BASE_URI);
    resolver.setAuthorizationRequestCustomizer(
        builder ->
            builder.authorizationRequestUri(
                uriBuilder -> uriBuilder.replacePath(authorizationPath.get()).build()));
    return resolver;
  }

  private static Kieli resolveLang(HttpServletRequest request) {
    return switch (request.getParameter("lang")) {
      case null -> Kieli.FI;
      case "fi" -> Kieli.FI;
      case "sv" -> Kieli.SV;
      default -> Kieli.EN;
    };
  }
}
