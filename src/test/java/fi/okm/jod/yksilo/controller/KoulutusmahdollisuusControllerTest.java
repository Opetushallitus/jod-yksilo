/*
 * Copyright (c) 2026 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.controller;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import fi.okm.jod.yksilo.config.mapping.MappingConfig;
import fi.okm.jod.yksilo.errorhandler.ErrorInfoFactory;
import fi.okm.jod.yksilo.service.KoulutusmahdollisuusService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(value = KoulutusmahdollisuusController.class)
@Import({ErrorInfoFactory.class, MappingConfig.class})
@Execution(ExecutionMode.SAME_THREAD)
class KoulutusmahdollisuusControllerTest {

  @Autowired private MockMvc mockMvc;

  @MockitoBean private KoulutusmahdollisuusService service;

  @Test
  @WithMockUser
  void shouldAllowSharedCaching() throws Exception {
    when(service.findAll(any(Pageable.class))).thenReturn(Page.empty());
    when(service.findAllFull(any(), any(Pageable.class))).thenReturn(Page.empty());

    mockMvc
        .perform(get("/api/koulutusmahdollisuudet"))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("public")));
    mockMvc
        .perform(get("/api/koulutusmahdollisuudet/full"))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("public")));
    mockMvc
        .perform(get("/api/koulutusmahdollisuudet/{id}", UUID.randomUUID()))
        .andExpect(status().isOk())
        .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("public")));
  }
}
