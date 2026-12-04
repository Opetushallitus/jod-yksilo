/*
 * Copyright (c) 2025 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.config.oauth2;

import org.jspecify.annotations.Nullable;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * An OAuth2 client registration that the frontend authorizes, with the query parameters that tell
 * the frontend callback how the authorization ended.
 */
public record Oauth2Integration(
    String registrationId, Result authorized, Result cancelled, Result failed) {

  /** A query parameter, without a value when {@code value} is null. */
  public record Result(String param, @Nullable String value) {

    public Result(String param) {
      this(param, null);
    }

    UriComponentsBuilder appendTo(UriComponentsBuilder uri) {
      return value == null ? uri.queryParam(param) : uri.queryParam(param, value);
    }
  }
}
