/*
 * Copyright (c) 2026 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.config.datasource;

import static org.assertj.core.api.Assertions.assertThat;

import com.zaxxer.hikari.HikariDataSource;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.autoconfigure.ConfigurationPropertiesRebinderAutoConfiguration;
import org.springframework.cloud.autoconfigure.RefreshAutoConfiguration;
import org.springframework.cloud.context.environment.EnvironmentChangeEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.rds.RdsClient;

class RdsDataSourceConfigTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  RefreshAutoConfiguration.class,
                  ConfigurationPropertiesRebinderAutoConfiguration.class))
          .withUserConfiguration(TestConfig.class, RdsDataSourceConfig.class)
          .withPropertyValues(
              "spring.datasource.type=" + RdsIamAuthHikariDataSource.class.getName(),
              "spring.datasource.url=jdbc:postgresql://localhost:5432/yksilo",
              "spring.datasource.username=yksilo",
              "spring.datasource.hikari.maximum-pool-size=7");

  @Test
  void bindsHikariProperties() {
    contextRunner.run(
        context ->
            assertThat(context.getBean(HikariDataSource.class).getMaximumPoolSize()).isEqualTo(7));
  }

  @Test
  void keepsConnectionSettingsAfterEnvironmentChange() {
    contextRunner.run(
        context -> {
          var source = context.getSourceApplicationContext();
          source.publishEvent(new EnvironmentChangeEvent(source, Set.of("jod.changed")));

          var dataSource = context.getBean(HikariDataSource.class);
          assertThat(dataSource.getJdbcUrl()).isEqualTo("jdbc:postgresql://localhost:5432/yksilo");
          assertThat(dataSource.getCredentials().getUsername()).isEqualTo("yksilo");
          assertThat(dataSource.getCredentials().getPassword()).contains("DBUser=yksilo");
        });
  }

  @Configuration(proxyBeanMethods = false)
  @EnableConfigurationProperties(DataSourceProperties.class)
  static class TestConfig {
    @Bean
    RdsClient rdsClient() {
      return RdsClient.builder()
          .region(Region.EU_WEST_1)
          .credentialsProvider(() -> AwsBasicCredentials.create("accessKey", "secretKey"))
          .build();
    }
  }
}
