/*
 * Copyright (c) 2026 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.config;

import java.net.URI;
import org.jspecify.annotations.Nullable;

public final class CallbackPath {

  private CallbackPath() {}

  /**
   * Returns the normalized, percent-encoded path of the callback, or null if it is not under the
   * given base path.
   */
  public static @Nullable String of(URI callback, String basePath) {
    // Browsers treat %2e as a dot when resolving dot segments. Other characters must stay encoded,
    // since decoding could turn the path into another host, e.g. /%2Fhost into //host.
    var path =
        URI.create(callback.toASCIIString().replaceAll("(?i)%2e", ".")).normalize().getRawPath();
    // Normalization leaves the parent segments that go above the root at the start of the path
    return path != null && path.startsWith(basePath + "/") && !path.startsWith("/..") ? path : null;
  }
}
