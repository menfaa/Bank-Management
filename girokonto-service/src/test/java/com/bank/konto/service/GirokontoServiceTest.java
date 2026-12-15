package com.bank.konto.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.bank.common.Betrag;
import com.bank.common.IBAN;
import com.bank.common.InhaberID;
import com.bank.common.events.PaymentCompletedEvent;
import com.bank.konto.domain.Girokonto;
import com.bank.konto.domain.Kontoauszug;
import com.bank.konto.facory.GirokontoFactory;
import com.bank.konto.repository.GirokontoRepository;

/**
 * Testet die Buchung abgeschlossener Zahlungen auf dem Girokonto.
 */
@ExtendWith(MockitoExtension.class)
class GirokontoServiceTest {

    private static final String IBAN_WERT = "DE12345678901234567890";

    @Mock
    private GirokontoRepository repository;
    @Mock
    private GirokontoFactory factory;
    @InjectMocks
    private GirokontoService service;

    private Girokonto konto;

    @BeforeEach
    void kontoMitStartguthaben() {
        konto = new Girokonto(new IBAN(IBAN_WERT), new InhaberID("I-1"));
        konto.addKontoauszug(
                new Kontoauszug(konto.getIban(), LocalDate.now(), new Betrag(100.0), "Einzahlung"));
    }

    @Test
    void zahlungSenktKontostand() {
        when(repository.findByIban(new IBAN(IBAN_WERT))).thenReturn(Optional.of(konto));

        service.addKontoauszugNachZahlung(zahlung(30.0));

        assertThat(konto.getKontostand().betrag().wert()).isEqualTo(70.0);
        verify(repository).save(konto);
    }

    @Test
    void zahlungErscheintAlsNegativerKontoauszug() {
        when(repository.findByIban(new IBAN(IBAN_WERT))).thenReturn(Optional.of(konto));

        service.addKontoauszugNachZahlung(zahlung(30.0));

        assertThat(konto.getKontoauszuege()).hasSize(2);
        Kontoauszug auszug = konto.getKontoauszuege().get(1);
        assertThat(auszug.getBetrag().wert()).isEqualTo(-30.0);
        assertThat(auszug.getVerwendungszweck()).isEqualTo("Einkauf");
    }

    @Test
    void negativerZahlungsbetragErhoehtKontostandNicht() {
        when(repository.findByIban(new IBAN(IBAN_WERT))).thenReturn(Optional.of(konto));

        service.addKontoauszugNachZahlung(zahlung(-30.0));

        assertThat(konto.getKontostand().betrag().wert()).isEqualTo(70.0);
    }

    @Test
    void unbekanntesKontoWirdNichtGespeichert() {
        when(repository.findByIban(any())).thenReturn(Optional.empty());

        service.addKontoauszugNachZahlung(zahlung(30.0));

        verify(repository, never()).save(any());
    }

    private static PaymentCompletedEvent zahlung(double betrag) {
        return new PaymentCompletedEvent(IBAN_WERT, "Z-1", "Kartenzahlung", "Einkauf", betrag);
    }
}
