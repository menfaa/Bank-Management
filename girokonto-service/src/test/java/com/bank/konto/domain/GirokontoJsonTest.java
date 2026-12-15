package com.bank.konto.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

/**
 * Testet, wie der Request-Body beim Anlegen eines Girokontos gelesen wird.
 */
class GirokontoJsonTest {

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void anfangsguthabenWirdUebernommen() {
        Girokonto konto = mapper.readValue("""
                {"iban": {"value": "DE12345678901234567890"},
                 "inhaberId": {"value": "I-1"},
                 "kontostand": {"betrag": {"wert": 1000.0}}}
                """, Girokonto.class);

        assertThat(konto.getIban().getValue()).isEqualTo("DE12345678901234567890");
        assertThat(konto.getKontostand().betrag().wert()).isEqualTo(1000.0);
    }

    @Test
    void ohneAnfangsguthabenIstKontostandNull() {
        Girokonto konto = mapper.readValue("""
                {"iban": {"value": "DE12345678901234567890"},
                 "inhaberId": {"value": "I-1"}}
                """, Girokonto.class);

        assertThat(konto.getKontostand().betrag().wert()).isZero();
    }
}
