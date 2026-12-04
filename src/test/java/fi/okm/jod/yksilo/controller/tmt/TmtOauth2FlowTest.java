/*
 * Copyright (c) 2025 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.controller.tmt;

import static fi.okm.jod.yksilo.config.mocklogin.MockJodUserImpl.ROLE_FULL_USER;
import static fi.okm.jod.yksilo.config.mocklogin.MockJodUserImpl.ROLE_USER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sun.net.httpserver.HttpServer;
import fi.okm.jod.yksilo.config.SecurityConfig;
import fi.okm.jod.yksilo.config.SessionLoginAttribute;
import fi.okm.jod.yksilo.config.mocklogin.MockJodUserImpl;
import fi.okm.jod.yksilo.config.tmt.TmtConfiguration;
import fi.okm.jod.yksilo.config.tmt.TmtSecurityConfig;
import fi.okm.jod.yksilo.errorhandler.ErrorInfoFactory;
import fi.okm.jod.yksilo.service.tmt.TmtExportService;
import fi.okm.jod.yksilo.service.tmt.TmtImportService;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.cloud.autoconfigure.RefreshAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Scope;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

/** Runs the TMT OAuth2 authorization code flow through the real TMT security filter chains. */
@WebMvcTest(TmtProfileController.class)
@Import({
  ErrorInfoFactory.class,
  SecurityConfig.class,
  TmtSecurityConfig.class,
  TmtOauth2FlowTest.Config.class
})
@ImportAutoConfiguration(RefreshAutoConfiguration.class)
@EnableConfigurationProperties(TmtConfiguration.class)
@TestPropertySource(
    properties = {
      "jod.tmt.enabled=true",
      "jod.tmt.export-api.authorization-path.fi=/vienti/luvitus",
      "jod.tmt.export-api.kipa-subscription-key=key",
      "jod.tmt.import-api.authorization-path.fi=/haku/luvitus",
      "jod.tmt.import-api.kipa-subscription-key=key"
    })
@Execution(ExecutionMode.SAME_THREAD)
class TmtOauth2FlowTest {

  private static final String CONTEXT_PATH = "/yksilo";
  private static final String RESPONSE_URL = "http://localhost/yksilo/oauth2/response/";
  private static final String FRONTEND_PATH = "/yksilo/fi/omat-sivuni/osaamiseni";

  /* TmtSecurityConfig builds the token client with its own request factory, so a real server. */
  private static final TokenServer tokenServer = new TokenServer();

  @Autowired private MockMvc mockMvc;

  @MockitoBean private TmtExportService exportService;
  @MockitoBean private TmtImportService importService;

  private final MockHttpSession session = new MockHttpSession();

  @AfterAll
  static void stopTokenServer() {
    tokenServer.stop();
  }

  @ParameterizedTest
  @ValueSource(strings = {"tmt-vienti", "tmt-haku"})
  @WithUserDetails("full")
  void shouldReturnToFrontendAsAuthorized_whenTmtGrantsAccess(String registrationId)
      throws Exception {
    authorizeSuccessfully(registrationId);

    assertThat(session.getAttribute(SessionLoginAttribute.CALLBACK_FRONTEND.getKey())).isNull();
  }

  @Test
  @WithUserDetails("full")
  void shouldReturnToFrontendAsCancelled_whenUserDeniesAccessInTmt() throws Exception {
    var state = authorizeAndGetState("tmt-vienti");

    var errorRedirect =
        mockMvc
            .perform(response("tmt-vienti").param("state", state).param("error", "access_denied"))
            .andExpect(status().is3xxRedirection())
            .andReturn()
            .getResponse()
            .getRedirectedUrl();

    mockMvc
        .perform(inBrowserSession(get(errorRedirect)))
        .andExpect(status().isSeeOther())
        .andExpect(redirectedUrl(FRONTEND_PATH + "?error=authorization_cancelled"));
  }

  @Test
  @WithUserDetails("full")
  void shouldReturnToFrontendAsFailed_whenTokenExchangeFails() throws Exception {
    var state = authorizeAndGetState("tmt-vienti");
    tokenServer.respond(400, "{\"error\":\"invalid_grant\"}");

    var errorRedirect =
        mockMvc
            .perform(response("tmt-vienti").param("state", state).param("code", "code"))
            .andExpect(status().is3xxRedirection())
            .andReturn()
            .getResponse()
            .getRedirectedUrl();

    mockMvc
        .perform(inBrowserSession(get(errorRedirect)))
        .andExpect(status().isSeeOther())
        .andExpect(redirectedUrl(FRONTEND_PATH + "?error=authorization_failed"));
  }

  @Test
  @WithUserDetails("full")
  void shouldNotReportAuthorized_whenResponseEndpointIsReopenedAfterAuthorization()
      throws Exception {
    authorizeSuccessfully("tmt-vienti");
    authorizeAndGetState("tmt-vienti");

    mockMvc
        .perform(response("tmt-vienti").param("state", "stale").param("code", "code"))
        .andExpect(status().isSeeOther())
        .andExpect(redirectedUrl(FRONTEND_PATH + "?error=authorization_failed"));
  }

  @Test
  @WithUserDetails("full")
  void shouldRequireNewAuthorization_whenExportingAgain() throws Exception {
    authorizeSuccessfully("tmt-vienti");

    mockMvc.perform(export()).andExpect(status().isOk());
    mockMvc.perform(export()).andExpect(status().isBadRequest());
  }

  private MockHttpServletRequestBuilder export() {
    return inBrowserSession(post(CONTEXT_PATH + "/api/integraatiot/tmt/vienti")).with(csrf());
  }

  private void authorizeSuccessfully(String registrationId) throws Exception {
    var state = authorizeAndGetState(registrationId);
    tokenServer.respond(
        200, "{\"access_token\":\"tmt-token\",\"token_type\":\"Bearer\",\"expires_in\":300}");

    mockMvc
        .perform(response(registrationId).param("state", state).param("code", "code"))
        .andExpect(redirectedUrl("http://localhost" + FRONTEND_PATH + "?authorized"));
  }

  /** The browser decodes the state before TMT redirects back with it, so the test must too. */
  private String authorizeAndGetState(String registrationId) throws Exception {
    var location =
        mockMvc
            .perform(
                inBrowserSession(get(CONTEXT_PATH + "/oauth2/authorization/" + registrationId))
                    .param("callback", "http://localhost" + FRONTEND_PATH + "?foo=bar"))
            .andExpect(status().is3xxRedirection())
            .andReturn()
            .getResponse()
            .getRedirectedUrl();
    var state = UriComponentsBuilder.fromUriString(location).build().getQueryParams();
    return URLDecoder.decode(state.getFirst("state"), StandardCharsets.UTF_8);
  }

  private MockHttpServletRequestBuilder response(String registrationId) {
    return inBrowserSession(get(RESPONSE_URL + registrationId));
  }

  private MockHttpServletRequestBuilder inBrowserSession(MockHttpServletRequestBuilder request) {
    return request.contextPath(CONTEXT_PATH).session(session);
  }

  private static final class TokenServer {
    private final HttpServer server;
    private volatile int status;
    private volatile String body;

    TokenServer() {
      try {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
      server.createContext(
          "/token",
          exchange -> {
            var bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, bytes.length);
            try (var out = exchange.getResponseBody()) {
              out.write(bytes);
            }
          });
      server.start();
    }

    void respond(int status, String body) {
      this.status = status;
      this.body = body;
    }

    String tokenUri() {
      return "http://localhost:" + server.getAddress().getPort() + "/token";
    }

    void stop() {
      server.stop(0);
    }
  }

  @TestConfiguration
  static class Config {

    @Bean
    ClientRegistrationRepository clientRegistrationRepository() {
      return new InMemoryClientRegistrationRepository(
          registration("tmt-vienti"), registration("tmt-haku"));
    }

    private static ClientRegistration registration(String registrationId) {
      return ClientRegistration.withRegistrationId(registrationId)
          .clientId("jod")
          .clientSecret("secret")
          .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
          .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
          .redirectUri("{baseUrl}/oauth2/response/{registrationId}")
          .authorizationUri("https://tmt.test/authorize")
          .tokenUri(tokenServer.tokenUri())
          .build();
    }

    @Bean
    @Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
    RestClient.Builder restClientBuilder() {
      return RestClient.builder();
    }

    @Bean
    UserDetailsService userDetailsService() {
      return username ->
          "full".equals(username)
              ? new MockJodUserImpl(
                  username, UUID.nameUUIDFromBytes(username.getBytes()), ROLE_FULL_USER, ROLE_USER)
              : new MockJodUserImpl(username, UUID.nameUUIDFromBytes(username.getBytes()));
    }
  }
}
