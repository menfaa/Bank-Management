---
name: kafka-event
description: Neues Kafka-Domain-Event zwischen den Bank-Management-Services einführen oder ein bestehendes erweitern – Event-Klasse in bank-common, Producer, Listener, Typ-Alias in KafkaConfig, Diagramm-Update. Verwenden, wenn Services asynchron kommunizieren sollen oder ein Topic/Event betroffen ist.
---

# Kafka-Event einführen

## Bestehende Events (Vorlagen)
| Event | Topic | Producer | Listener |
|---|---|---|---|
| `PaymentRequestedEvent` | `payment-requested` | `girokonto-service` `strategy/KartenPaymentStrategy`, `SepaPaymentStrategy` | `zahlungs-service` `service/PaymentRequestedListener` |
| `PaymentCompletedEvent` | `payment-completed` | `zahlungs-service` `ZahlungsService.saveZahlung` | `girokonto-service` `service/PaymentEventListener` |
| `InhaberDeletedEvent` | `inhaber-deleted` | `kunden-service` `InhaberService` | `girokonto-service` `service/GirokontoKafkaListener` |

## 1. Event-Klasse in `bank-common`
`bank-common/src/main/java/com/bank/common/events/<Name>Event.java`, im Muster von `PaymentCompletedEvent`:
- `implements Serializable`, öffentlicher No-Arg-Konstruktor, Getter und Setter (für die Jackson-Deserialisierung)
- Name in der Vergangenheitsform (`...Completed`, `...Deleted`, `...Requested`)
- Nur IDs und Werte übertragen, keine Entities
- Bestehende Events nur abwärtskompatibel ändern: Felder ergänzen, nicht umbenennen oder entfernen

## 2. Producer
- `KafkaTemplate<String, <Name>Event>` per Konstruktor injizieren.
- `kafkaTemplate.send("<topic>", <key>, event)`: Als Key bevorzugt die Aggregat-ID (z. B. IBAN), damit die Reihenfolge pro Konto erhalten bleibt.
- Topic-Namen in kebab-case.
- Event erst senden, nachdem gespeichert wurde. Bei Bedarf `@TransactionalEventListener` bzw. Outbox als Hinweis nennen.

## 3. Listener im empfangenden Service
```java
@KafkaListener(topics = "<topic>", groupId = "<service-name>")
public void handle<Name>(<Name>Event event) { ... }
```
- Klasse in `service/`, Logik an den Service delegieren.
- **Idempotent** gestalten, denn Kafka liefert mindestens einmal (doppelte Zustellung darf nichts doppelt buchen).
- Fehlendes Aggregat bewusst behandeln (loggen, nicht still ignorieren).

## 4. Typ-Mapping (wichtig, sonst ClassCastException/LinkedHashMap)
In `config/KafkaConfig.java` des **empfangenden** Service den Alias ergänzen:
```java
mappings.put("<name_snake_case>", <Name>Event.class);
```
Prüfen, dass der Producer denselben Alias im Typ-Header verwendet (die Producer-`KafkaConfig` bzw. `spring.json.type.mapping` in den Properties des Producers).

## 5. Tests
- Producer: `KafkaTemplate` mocken und `verify(kafkaTemplate).send(eq("<topic>"), any(<Name>Event.class))` bzw. mit Key prüfen.
- Listener: Unit-Test, der die Handler-Methode direkt aufruft und den Service-Aufruf verifiziert, einschließlich des Duplikat-Falls.

## 6. Doku
`event_digramm.txt` um den neuen Fluss ergänzen (gleicher ASCII-Stil). Wenn sich der Gesamtablauf ändert, auch `Sequenzdiagramm.txt` anpassen.

## Abschluss
`./gradlew :bank-common:build :<producer>:test :<consumer>:test`
