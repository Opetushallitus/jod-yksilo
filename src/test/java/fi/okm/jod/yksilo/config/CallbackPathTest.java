/*
 * Copyright (c) 2026 The Finnish Ministry of Education and Culture, The Finnish
 * The Ministry of Economic Affairs and Employment, The Finnish National Agency of
 * Education (Opetushallitus) and The Finnish Development and Administration centre
 * for ELY Centres and TE Offices (KEHA).
 *
 * Licensed under the EUPL-1.2-or-later.
 */

package fi.okm.jod.yksilo.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CallbackPathTest {

  @ParameterizedTest
  @CsvSource({
    "/yksilo/fi/a%20b, /yksilo/fi/a%20b",
    "/yksilo/fi/työ, /yksilo/fi/ty%C3%B6",
    "/yksilo/fi/%2E%2e/sv, /yksilo/sv",
  })
  void shouldReturnNormalizedEncodedPath(URI callback, String expected) {
    assertThat(CallbackPath.of(callback, "/yksilo")).isEqualTo(expected);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/other",
        "/yksilo-other/fi",
        "/yksilo/../other",
        "/yksilo/%2e%2E/other",
        "yksilo/fi",
        "mailto:user@evil.example",
      })
  void shouldRejectCallbackOutsideBasePath(URI callback) {
    assertThat(CallbackPath.of(callback, "/yksilo")).isNull();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "/../other",
        "fi",
        "http%3A%2F%2Fevil.example",
      })
  void shouldRejectCallbackOutsideRoot_whenBasePathIsEmpty(URI callback) {
    assertThat(CallbackPath.of(callback, "")).isNull();
  }

  @Test
  void shouldNotDecodePathIntoAnotherHost() {
    assertThat(CallbackPath.of(URI.create("/%2Fevil.example"), "")).isEqualTo("/%2Fevil.example");
  }
}
