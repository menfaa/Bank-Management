package com.bank.konto.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestTemplate;

import com.bank.common.IBAN;
import com.bank.common.InhaberID;
import com.bank.common.events.PaymentRequestedEvent;
import com.bank.konto.domain.Girokonto;
import com.bank.konto.middleware.security.SecurityConfig;
import com.bank.konto.service.GirokontoService;

/**
 * Testet den Endpoint POST /api/girokonten/{iban}/sepapayment.
 */
@WebMvcTest(GirokontoController.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = "kunden.service.url=http://test/")
class GirokontoControllerSepaTest {

    private static final String IBAN_WERT = "DE12345678901234567890";
    private static final String URL = "/api/girokonten/{iban}/sepapayment";
    private static final String GUELTIG = """
            {"betrag": {"wert": 25.5}, "verwendungszweck": "Miete",
             "empfaengerIban": "DE99", "empfaengerName": "Vermieter"}
            """;

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private GirokontoService service;
    @MockitoBean
    private RestTemplate restTemplate;
    @MockitoBean
    private KafkaTemplate<String, PaymentRequestedEvent> kafkaTemplate;
    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void sendetPaymentRequestedEventMitEmpfaenger() throws Exception {
        when(service.findByIban(IBAN_WERT))
                .thenReturn(new Girokonto(new IBAN(IBAN_WERT), new InhaberID("I-1")));

        mvc.perform(post(URL, IBAN_WERT).with(jwt())
                .contentType(MediaType.APPLICATION_JSON).content(GUELTIG))
                .andExpect(status().isAccepted());

        ArgumentCaptor<PaymentRequestedEvent> event = ArgumentCaptor.forClass(PaymentRequestedEvent.class);
        verify(kafkaTemplate).send(eq("payment-requested"), event.capture());
        assertThat(event.getValue().getGirokontoIban()).isEqualTo(IBAN_WERT);
        assertThat(event.getValue().getBetrag().wert()).isEqualTo(25.5);
        assertThat(event.getValue().getVerwendungszweck()).isEqualTo("Miete");
        assertThat(event.getValue().getEmpfaengerIban()).isEqualTo("DE99");
        assertThat(event.getValue().getEmpfaengerName()).isEqualTo("Vermieter");
        // Ohne Kartendaten erkennt der zahlungs-service die Zahlung als SEPA
        assertThat(event.getValue().getKartennummer()).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"betrag\": {\"wert\": 10}, \"empfaengerName\": \"Vermieter\"}",
            "{\"betrag\": {\"wert\": 10}, \"empfaengerIban\": \"DE99\", \"empfaengerName\": \" \"}",
            "{\"empfaengerIban\": \"DE99\", \"empfaengerName\": \"Vermieter\"}",
            "{\"betrag\": {\"wert\": 0}, \"empfaengerIban\": \"DE99\", \"empfaengerName\": \"Vermieter\"}",
            "{\"betrag\": {\"wert\": -10}, \"empfaengerIban\": \"DE99\", \"empfaengerName\": \"Vermieter\"}"
    })
    void unvollstaendigeAnfrageGibt400UndSendetNichts(String body) throws Exception {
        mvc.perform(post(URL, IBAN_WERT).with(jwt())
                .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(kafkaTemplate);
    }

    @Test
    void ohneTokenGibt401() throws Exception {
        mvc.perform(post(URL, IBAN_WERT)
                .contentType(MediaType.APPLICATION_JSON).content(GUELTIG))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(kafkaTemplate);
    }
}
