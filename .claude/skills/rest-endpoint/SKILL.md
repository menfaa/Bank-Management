---
name: rest-endpoint
description: Neuen REST-Endpoint in einem Bank-Management-Service anlegen (girokonto-, kunden- oder zahlungs-service) – Controller, Service-Methode, OpenAPI, Security-Freigabe, Test und .http-Beispiel. Verwenden, wenn ein Endpoint/eine API/eine Route hinzugefügt oder geändert werden soll.
---

# Neuen REST-Endpoint anlegen

## 1. Ort bestimmen
| Service | Controller | Basis-Pfad | .http-Datei |
|---|---|---|---|
| girokonto-service | `com.bank.konto.controller.GirokontoController` | `/api/girokonten` | `girokonto.http` |
| kunden-service | `com.bank.kunde.controller.InhaberController` | siehe Klasse | `kunde.http` |
| zahlungs-service | `com.bank.zahlung.controller.ZahlungsController` | siehe Klasse | `zahlung.http` |

Lies den Ziel-Controller vollständig und übernimm seinen Stil. `*WebController` sind Thymeleaf-Seiten und keine REST-APIs.

## 2. Service-Methode
- Fachlogik gehört in den Service (`service/*Service.java`), nicht in den Controller.
- Für schreibende Operationen `@Transactional` verwenden.
- Strings sofort in Value Objects umwandeln (`new IBAN(...)`, `new InhaberID(...)`). Wenn nichts gefunden wird, die vorhandene Exception aus `execptions/` werfen oder dort eine neue anlegen.
- Zustandsänderungen am Aggregat über dessen Methoden vornehmen (z. B. `Girokonto.addKontoauszug`), nicht über Setter.

## 3. Controller-Methode
```java
@Operation(summary = "Kontostand eines Girokontos abrufen")
@GetMapping("/{iban}/kontostand")
public ResponseEntity<Kontostand> kontostand(@PathVariable String iban) {
    return ResponseEntity.ok(service.findByIban(iban).getKontostand());
}
```
- `@Operation(summary = ...)` ist Pflicht (springdoc).
- Status-Codes: 201 bei Anlage, 204 bei Löschen ohne Body, 404 wenn nicht gefunden (nicht 500 wie der alte Handler).
- Request-Body bevorzugt als DTO (Muster `PaymentRequestDTO`) und nicht als Entity.
- Ruft der Endpoint einen anderen Service auf: RestTemplate mit JWT-Weitergabe wie in `GirokontoController.neuesKonto`. Eine Zustandsänderung in einem anderen Service läuft über ein Kafka-Event (Skill `kafka-event`).

## 4. Security
`<service>/src/main/java/.../middleware/security/SecurityConfig.java`: Standardmäßig ist der Endpoint durch `anyRequest().authenticated()` geschützt. Nur bei ausdrücklichem Wunsch nach `permitAll` hinzufügen und das im Ergebnis erwähnen.

## 5. Test
`@WebMvcTest(<Controller>.class)` mit `@MockitoBean` für Service, `KafkaTemplate` und `RestTemplate`, Authentifizierung per `.with(jwt())` aus `spring-security-test`. Details im Skill `tests-schreiben`.
Ausführen: `./gradlew :<service>:test --tests '*<Controller>Test'`

## 6. Dokumentation
Beispiel-Request in die passende `.http`-Datei schreiben. Für das Token `{{token}}` verwenden und keinen echten JWT einfügen (siehe Skill `lokal-starten`).

## Checkliste
- [ ] Service-Methode, bei Bedarf mit `@Transactional`
- [ ] Controller mit `@Operation` und passenden Status-Codes
- [ ] Security geprüft
- [ ] Test grün
- [ ] `.http`-Beispiel ergänzt
