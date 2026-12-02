/*
 * Copyright (c) 2026 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.config.login;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "jod.mpassid")
public record MpassidProperties(
    boolean enabled,
    @DefaultValue("1.2.246.562.24.") String onrOidPrefix,
    @DefaultValue("true") boolean validateOnrChecksum,
    @DefaultValue Oidc oidc) {

  public record Oidc(
      String clientId,
      String clientSecret,
      URI issuerUri,
      URI authorizationUri,
      URI tokenUri,
      URI jwksUri,
      URI logoutUri) {}
}
