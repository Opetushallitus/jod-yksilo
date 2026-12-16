/*
 * Copyright (c) 2026 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.config.login;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

import fi.okm.jod.yksilo.config.LoginSuccessHandler;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.web.DefaultRedirectStrategy;
import org.springframework.test.web.servlet.MockMvc;

class LoginControllerTest {

  private static final String CONTEXT_PATH = "/yksilo";

  private final MockMvc mockMvc =
      standaloneSetup(new LoginController(new MpassidProperties(true, "", true, null))).build();
  private final LoginSuccessHandler loginSuccessHandler =
      new LoginSuccessHandler(Duration.ofMinutes(1), new DefaultRedirectStrategy());

  @Test
  void shouldReturnToCallbackAfterLogin() throws Exception {
    assertThat(loginWithCallback("/fi/omat%20sivuni")).isEqualTo("/yksilo/fi/omat%20sivuni");
  }

  @ParameterizedTest
  @ValueSource(strings = {"http%3A%2F%2Fevil.example", "/../other"})
  void shouldReturnToFrontPageAfterLogin_whenCallbackIsOutsideApplication(String callback)
      throws Exception {
    assertThat(loginWithCallback(callback)).isEqualTo("/yksilo/");
  }

  /** Returns the URL that the user is redirected to after a successful login. */
  private String loginWithCallback(String callback) throws Exception {
    var session = new MockHttpSession();
    mockMvc.perform(
        get(CONTEXT_PATH + "/login")
            .contextPath(CONTEXT_PATH)
            .session(session)
            .param("method", "mpassid")
            .param("callback", callback));

    var request = new MockHttpServletRequest();
    request.setContextPath(CONTEXT_PATH);
    request.setSession(session);
    var response = new MockHttpServletResponse();
    loginSuccessHandler.onAuthenticationSuccess(request, response, null);
    return response.getRedirectedUrl();
  }
}
