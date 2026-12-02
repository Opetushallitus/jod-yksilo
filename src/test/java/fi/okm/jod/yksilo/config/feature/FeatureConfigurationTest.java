/*
 * Copyright (c) 2026 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.config.feature;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.autoconfigure.ConfigurationPropertiesRebinderAutoConfiguration;
import org.springframework.cloud.autoconfigure.RefreshAutoConfiguration;
import org.springframework.cloud.context.refresh.ContextRefresher;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;

class FeatureConfigurationTest {

  @Test
  void appliesChangedFlagsAfterRefresh() {
    try (var context =
        new SpringApplicationBuilder(TestConfig.class)
            .web(WebApplicationType.NONE)
            .properties("jod.feature.flags.KOSKI=false")
            .run()) {
      var features = context.getBean(FeatureConfiguration.class);
      assertThat(features.isFeatureEnabled(Feature.KOSKI)).isFalse();

      context
          .getEnvironment()
          .getPropertySources()
          .addFirst(new MapPropertySource("changed", Map.of("jod.feature.flags.KOSKI", "true")));
      context.getBean(ContextRefresher.class).refresh();

      assertThat(features.isFeatureEnabled(Feature.KOSKI)).isTrue();
    }
  }

  @Configuration(proxyBeanMethods = false)
  @ImportAutoConfiguration({
    RefreshAutoConfiguration.class,
    ConfigurationPropertiesRebinderAutoConfiguration.class
  })
  @EnableConfigurationProperties(FeatureConfiguration.class)
  static class TestConfig {}
}
