/*
 * Copyright (c) 2025 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.controller.profiili;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fi.okm.jod.yksilo.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
class KoulutusKokonaisuusControllerTest extends IntegrationTest {

  @Autowired private MockMvc mockMvc;

  @WithUserDetails("test")
  @Test
  void shouldIgnoreKoulutuskoodiGivenByTheUser() throws Exception {
    var payload =
        """
            {
              "nimi": {"fi": "Oppilaitos"},
              "koulutukset": [{"nimi": {"fi": "Koulutus"}, "koulutuskoodi": "772101"}]
            }
            """;
    var location =
        mockMvc
            .perform(
                post("/api/profiili/koulutuskokonaisuudet")
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(payload))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getHeader("Location");

    mockMvc
        .perform(get(location))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.koulutukset[*]", hasSize(1)))
        .andExpect(jsonPath("$.koulutukset[*].koulutuskoodi", everyItem(nullValue())));
  }
}
