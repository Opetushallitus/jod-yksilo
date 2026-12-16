/*
 * Copyright (c) 2025 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.config.oauth2;

import fi.okm.jod.yksilo.config.SessionLoginAttribute;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.net.URI;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.security.web.savedrequest.SimpleSavedRequest;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Makes the OAuth2 authorization code grant filter redirect a successful authorization straight to
 * the frontend callback saved by {@link Oauth2CallbackFilter}.
 */
final class Oauth2CallbackRequestCache implements RequestCache {
  private static final String CALLBACK_KEY = SessionLoginAttribute.CALLBACK_FRONTEND.getKey();

  private final Oauth2Integration.Result authorized;

  Oauth2CallbackRequestCache(Oauth2Integration integration) {
    this.authorized = integration.authorized();
  }

  /** Returns the frontend callback with the given result and clears the saved one. */
  static URI takeCallback(HttpServletRequest request, Oauth2Integration.Result result) {
    var uri = result.appendTo(UriComponentsBuilder.fromPath(callbackPath(request)));
    removeCallback(request);
    return uri.build(true).toUri();
  }

  @Override
  public SavedRequest getRequest(HttpServletRequest request, HttpServletResponse response) {
    // Absolute, since the filter's redirect strategy prefixes relative URLs with the context path
    var uri =
        authorized.appendTo(
            ServletUriComponentsBuilder.fromContextPath(request)
                .replacePath(callbackPath(request)));
    return new SimpleSavedRequest(uri.build(true).toUriString());
  }

  @Override
  public void removeRequest(HttpServletRequest request, HttpServletResponse response) {
    removeCallback(request);
  }

  @Override
  public void saveRequest(HttpServletRequest request, HttpServletResponse response) {
    // The callback is saved by Oauth2CallbackFilter
  }

  @Override
  public HttpServletRequest getMatchingRequest(
      HttpServletRequest request, HttpServletResponse response) {
    return null;
  }

  private static String callbackPath(HttpServletRequest request) {
    if (request.getSession(false) instanceof HttpSession session
        && session.getAttribute(CALLBACK_KEY) instanceof String callback
        && !callback.isBlank()) {
      return callback;
    }
    return request.getContextPath() + "/";
  }

  private static void removeCallback(HttpServletRequest request) {
    if (request.getSession(false) instanceof HttpSession session) {
      session.removeAttribute(CALLBACK_KEY);
    }
  }
}
