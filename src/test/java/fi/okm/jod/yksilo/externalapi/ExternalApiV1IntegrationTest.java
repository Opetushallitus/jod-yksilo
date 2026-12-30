/*
 * Copyright (c) 2025 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.externalapi;

import static fi.okm.jod.yksilo.externalapi.v1.ExternalApiV1Controller.EXT_API_V1_PATH;
import static org.junit.jupiter.api.Assertions.assertEquals;

import fi.okm.jod.yksilo.IntegrationTest;
import fi.okm.jod.yksilo.dto.SivuDto;
import fi.okm.jod.yksilo.externalapi.v1.dto.ExtProfiiliDto;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.jdbc.SqlConfig;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.util.UriComponentsBuilder;

@SqlConfig(separator = ";;;")
@AutoConfigureRestTestClient
class ExternalApiV1IntegrationTest extends IntegrationTest {

  @Autowired private RestTestClient restTestClient;

  @Value("${jod.external-api.apiKey}")
  private String apiKey;

  @Sql(
      scripts = {"/data/cleanup.sql", "/data/add_10_yksiloa.sql"},
      executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
  @Sql(
      scripts = {"/data/cleanup.sql"},
      executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
  @Execution(ExecutionMode.SAME_THREAD)
  @Test
  void getProfiilit200() {
    String profiilitUrlWithParams =
        UriComponentsBuilder.fromPath(EXT_API_V1_PATH + "/profiilit")
            .queryParam("sivu", "0")
            .queryParam("koko", "5")
            .encode()
            .toUriString();

    final SivuDto<ExtProfiiliDto> profiiliSivu =
        restTestClient
            .get()
            .uri(profiilitUrlWithParams)
            .header(ExtApiKeyFilter.API_KEY_HEADER_NAME, apiKey)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(new ParameterizedTypeReference<SivuDto<ExtProfiiliDto>>() {})
            .returnResult()
            .getResponseBody();
    final ExtProfiiliDto testProfile = profiiliSivu.sisalto().getFirst();
    // check that collections contain members that add_10_yksiloa.sql added
    assertEquals(10, profiiliSivu.maara());
    assertEquals(5, profiiliSivu.sisalto().size());
    assertEquals(4, testProfile.osaamisKiinnostukset().size());
    assertEquals(5, testProfile.ammattiKiinnostukset().size());
    assertEquals(13, testProfile.suosikit().size());
    assertEquals(8, testProfile.paamaarat().size());
  }

  @Test
  void shouldRespond400WhenTooBigPageSize() {
    String profiilitUrlWithParams =
        UriComponentsBuilder.fromPath(EXT_API_V1_PATH + "/profiilit")
            .queryParam("sivu", "0")
            .queryParam("koko", "5000")
            .encode()
            .toUriString();
    restTestClient
        .get()
        .uri(profiilitUrlWithParams)
        .header(ExtApiKeyFilter.API_KEY_HEADER_NAME, apiKey)
        .exchange()
        .expectStatus()
        .isBadRequest();
  }

  @Sql(
      scripts = {"/data/cleanup.sql", "/data/add_10_yksiloa.sql"},
      executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
  @Sql(
      scripts = {"/data/cleanup.sql"},
      executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
  @Test
  void shouldRespondUnauthorized401WhenNoApiKey() {
    String profiilitUrlWithParams =
        UriComponentsBuilder.fromPath(EXT_API_V1_PATH + "/profiilit")
            .queryParam("sivu", "0")
            .queryParam("koko", "5")
            .encode()
            .toUriString();

    restTestClient.get().uri(profiilitUrlWithParams).exchange().expectStatus().isForbidden();
  }
}
