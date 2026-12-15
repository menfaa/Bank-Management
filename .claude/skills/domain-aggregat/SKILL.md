---
name: domain-aggregat
description: Neues DDD-Aggregat, eine Entity oder ein Value Object in Bank-Management anlegen bzw. ein Domänenmodell ändern – jMolecules-Annotationen, JPA-Mapping, Factory, Repository, Flyway-Migration, Unit-Test. Verwenden bei neuen Fachobjekten, neuen Feldern/Tabellen oder Domänenregeln.
---

# Aggregat / Value Object anlegen

Vorlagen: `girokonto-service/.../domain/Girokonto.java` (Aggregate Root), `Kontoauszug.java` (Entity im Aggregat), `Kontostand.java` und `bank-common/.../Betrag.java` (Value Objects), `facory/GirokontoFactory.java`, `repository/GirokontoRepository.java`.

## 1. Gehört es in `bank-common`?
Nur wenn mehrere Services den Typ wirklich brauchen (wie `IBAN`, `Betrag`). Sonst kommt er ins `domain/`-Paket des Service. Im Zweifel den Agent `ddd-architect` fragen.

## 2. Value Object
```java
@ValueObject
@Embeddable
public record Waehrung(String code) {
    public Waehrung {
        if (code == null || !code.matches("[A-Z]{3}"))
            throw new IllegalArgumentException("Ungültiger Währungscode: " + code);
    }
}
```
Unveränderlich, validiert sich selbst, keine Setter. In Entities per `@Embedded` und bei Bedarf `@AttributeOverride(name = "...", column = @Column(name = "..."))` einbinden.

## 3. Aggregate Root / Entity
- `@AggregateRoot` (jMolecules) und `@Entity` (JPA), Identität per `@Identity` und `@Id`.
- `protected` No-Arg-Konstruktor für JPA, fachlicher Konstruktor öffentlich.
- Invarianten in Methoden kapseln (Muster `addKontoauszug` aktualisiert den Kontostand). Keine öffentlichen Setter für Felder mit Invarianten.
- Andere Aggregate nur per ID referenzieren (z. B. `InhaberID`).
- `@Schema(description = ...)` für OpenAPI wie in `Girokonto`.

## 4. Factory und Repository
- Factory in `facory/` (Paketname bleibt so), annotiert mit `@Service`. Sie wandelt Rohwerte in Value Objects um.
- Repository in `repository/` als Spring-Data-Interface. Eigene Queries im Stil von `findByIbanWithKontoauszuege`.

## 5. Flyway-Migration (Pflicht bei Schemaänderung)
`<service>/src/main/resources/db/migration/V<nächste Version>__<Beschreibung>.sql`. Vorhandene Dateien ansehen: Das Schema ist `V1.0.0__Initial.sql`, also folgt z. B. `V1.0.1__Waehrung_hinzufuegen.sql`.
- Vorhandene Migrationen nie ändern, nur neue anlegen.
- Spaltennamen passend zu `@Column`/`@AttributeOverride` in snake_case.
- Hinweis: `ddl-auto=update` würde fehlende Migrationen lokal verdecken. Deshalb die Migration trotzdem schreiben.

## 6. Unit-Test
Reiner JUnit-Test ohne Spring für Konstruktor-Validierung und Invarianten, z. B. `ungueltigerCodeWirftException()` und `kontoauszugErhoehtKontostand()`.
`./gradlew :<modul>:test`
