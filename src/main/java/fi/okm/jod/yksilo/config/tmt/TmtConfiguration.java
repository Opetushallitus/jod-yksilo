/*
 * Copyright (c) 2025 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.config.tmt;

import fi.okm.jod.yksilo.domain.Kieli;
import java.net.URI;
import java.util.Map;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.cloud.context.config.annotation.RefreshScope;

@RefreshScope
@ConfigurationProperties(prefix = "jod.tmt")
@Getter
@RequiredArgsConstructor
public class TmtConfiguration {
  private final boolean enabled;
  private final Api exportApi;
  private final Api importApi;

  /**
   * TMT API endpoint and client settings.
   *
   * @param authorizationUrl Authorization endpoint base URL.
   * @param authorizationPath Localized path for the authorization endpoint.
   */
  public record Api(
      URI apiUrl,
      URI authorizationUrl,
      Map<Kieli, String> authorizationPath,
      URI tokenUrl,
      String kipaSubscriptionKey,
      String clientId,
      String clientSecret) {

    public String authorizationPath(Kieli kieli) {
      return authorizationPath.get(kieli);
    }
  }
}
