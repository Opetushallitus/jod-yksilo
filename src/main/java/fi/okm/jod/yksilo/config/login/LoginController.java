/*
 * Copyright (c) 2024 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.config.login;

import static fi.okm.jod.yksilo.config.SessionLoginAttribute.CALLBACK;
import static fi.okm.jod.yksilo.config.SessionLoginAttribute.LANG;
import static fi.okm.jod.yksilo.config.login.LoginConfig.MPASSID_REGISTRATION_ID;

import fi.okm.jod.yksilo.config.CallbackPath;
import fi.okm.jod.yksilo.domain.Kieli;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@ConditionalOnBean(LoginConfig.class)
@Hidden
class LoginController {

  private final MpassidProperties mpassidProperties;

  @Value("${jod.saml2.relying-party.registration-id}")
  private String registrationId;

  public static final String REDIRECT_URI = "/saml2/authenticate/{registrationId}";
  public static final String MPASSID_REDIRECT_URI =
      "/oauth2/authorization/" + MPASSID_REGISTRATION_ID;

  LoginController(MpassidProperties mpassidProperties) {
    this.mpassidProperties = mpassidProperties;
  }

  @GetMapping("/login")
  void login(
      @RequestParam(required = false) Kieli lang,
      @RequestParam(required = false) URI callback,
      @RequestParam(required = false) String method,
      HttpServletRequest request,
      HttpServletResponse response)
      throws IOException {

    if (lang != null) {
      request.getSession().setAttribute(LANG.getKey(), lang.toString());
    }
    if (callback != null) {
      // Relative to the context path, which the redirect strategy adds
      request.getSession().setAttribute(CALLBACK.getKey(), CallbackPath.of(callback, ""));
    }

    if (mpassidProperties.enabled() && MPASSID_REGISTRATION_ID.equals(method)) {
      response.sendRedirect(request.getContextPath() + MPASSID_REDIRECT_URI);
    } else {
      response.sendRedirect(
          request.getContextPath() + REDIRECT_URI.replace("{registrationId}", registrationId));
    }
  }
}
