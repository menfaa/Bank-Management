package com.bank.zahlung.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import com.bank.common.Betrag;
import com.bank.zahlung.domain.Kartenzahlung;
import com.bank.zahlung.domain.SEPAUeberweisung;
import com.bank.zahlung.domain.Zahlung;

import jakarta.persistence.EntityManager;

/**
 * Beide Zahlungsarten liegen in einer Tabelle (Single Table Inheritance).
 * Pflichtspalten einer Art dürfen deshalb das Speichern der anderen nicht verhindern.
 */
// H2 mit Connection-Pool: Der CHECK auf "zahlungsart" braucht die Verbindung, die die Tabelle angelegt hat
@DataJpaTest(properties = {
        "spring.test.database.replace=none",
        "spring.datasource.url=jdbc:h2:mem:zahlung",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password="
})
class ZahlungsRepositoryTest {

    @Autowired
    private ZahlungsRepository repository;
    @Autowired
    private EntityManager entityManager;

    @Test
    void speichertSepaUeberweisung() {
        Zahlung gelesen = speichernUndLesen(new SEPAUeberweisung("DE11", "DE99", "Vermieter",
                new Betrag(25.0), LocalDate.now(), "Miete"));

        assertThat(gelesen).isInstanceOfSatisfying(SEPAUeberweisung.class, sepa -> {
            assertThat(sepa.getAuftraggeberIban()).isEqualTo("DE11");
            assertThat(sepa.getEmpfaengerIban()).isEqualTo("DE99");
        });
    }

    @Test
    void speichertKartenzahlung() {
        Zahlung gelesen = speichernUndLesen(new Kartenzahlung("DE11", LocalDate.now(),
                new Betrag(50.0), "Einkauf", "1234", "Testshop"));

        assertThat(gelesen).isInstanceOfSatisfying(Kartenzahlung.class,
                karte -> assertThat(karte.getGirokontoIban()).isEqualTo("DE11"));
    }

    private Zahlung speichernUndLesen(Zahlung zahlung) {
        repository.save(zahlung);
        entityManager.flush();
        entityManager.clear();
        return repository.findById(zahlung.getId()).orElseThrow();
    }
}
