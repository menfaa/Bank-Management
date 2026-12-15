# Bank-Management – Hinweise für Claude

Banking-Demo aus Spring-Boot-Microservices nach Domain-Driven Design. Gradle-Multi-Modul (Gradle 9.3.1), Java 17, Spring Boot 4.0.1.

## Architektur
| Modul | Port | Aufgabe |
|---|---|---|
| `bank-common` | – | Gemeinsame Value Objects (`Betrag`, `IBAN`, `InhaberID`) und Kafka-Events (`com.bank.common.events`). Reine Bibliothek, kein bootJar. |
| `girokonto-service` | 9000 | Girokonten, Kontoauszüge, Kontostand. Löst Zahlungen per Strategy aus (`KartenPaymentStrategy`, `SepaPaymentStrategy`). |
| `kunden-service` | 9001 | Kontoinhaber (`Inhaber`). Sendet `InhaberDeletedEvent`. |
| `zahlungs-service` | 9002 | Zahlungen (`Kartenzahlung`, `SEPAUeberweisung`). |
| `admin-server` | 8085 | Spring Boot Admin für Actuator. |

Infrastruktur über `compose.yml`: Kafka (9092 Host / 9093 intern), Keycloak (Host 8081, Realm `myRealm`), je Service eine PostgreSQL (5432–5436).

Anmeldung: OAuth2/OpenID Connect über Keycloak. Webseiten nutzen den Authorization Code Flow mit PKCE (`keycloak.js`), jeder Service prüft das JWT selbst als Resource Server (`SecurityConfig`). Details in `docs/index.html`, Abschnitt OAuth2.

Kafka-Topics: `payment-requested` (girokonto → zahlung), `payment-completed` (zahlung → girokonto), `inhaber-deleted` (kunde → girokonto).
Der genaue Ablauf steht in `event_digramm.txt`, `Sequenzdiagramm.txt` und `Architekturdiagramm.txt`. Bei Änderungen am Ablauf diese Dateien mitpflegen.

## Befehle
```bash
./gradlew clean build                    # alles bauen + testen (wie CI)
./gradlew :girokonto-service:test        # Tests eines Moduls
./gradlew :girokonto-service:compileJava # schneller Compile-Check
./gradlew :girokonto-service:bootRun     # einzeln starten (braucht DB/Kafka/Keycloak)
docker compose up --build -d             # komplette Umgebung
docker compose logs -f girokonto-service
```
Manuelle API-Tests über `girokonto.http`, `kunde.http` und `zahlung.http` (REST-Client). Swagger-UI unter `http://localhost:<port>/swagger-ui.html`.
CI: `.github/workflows/gradle-docker.yml` (JDK 17, `./gradlew clean build`, dann `docker compose up`).

## Konventionen
- Paketstruktur pro Service: `controller/ service/ domain/ repository/ facory/ execptions/ strategy/ observer/ middleware/ config/`.
  Die Tippfehler `facory` und `execptions` sind bekannt. Bitte nicht nebenbei umbenennen, neue Klassen kommen in diese Pakete.
- DDD mit jMolecules: `@AggregateRoot`, `@Identity`, `@ValueObject`, `@Entity` (DDD) an Domänenklassen. Value Objects sind Java-Records und `@Embeddable`.
- Alles, was mehrere Services teilen (Events, Value Objects), gehört nach `bank-common`. Ein Service liest nie die Datenbank eines anderen Services.
- Kommunikation zwischen Services nur über Kafka-Events oder REST mit weitergereichtem JWT (siehe `GirokontoController.neuesKonto`).
- Neue Event-Typen in der `KafkaConfig` des empfangenden Service als Typ-Alias registrieren (`typeMapper.setIdClassMapping`).
- Jeder REST-Endpoint bekommt `@Operation(summary = ...)`. Öffentliche Pfade werden ausdrücklich in `middleware/security/SecurityConfig` freigegeben, alles andere braucht ein JWT.
- Schemaänderungen nur per Flyway in `src/main/resources/db/migration`. Benennung wie vorhanden: `V1.0.1__Beschreibung.sql`.
- Code-Kommentare und Fachbegriffe auf Deutsch (Girokonto, Inhaber, Zahlung, Kontoauszug).
- Tests: JUnit 5 und Mockito über `spring-boot-starter-test`. Ablage in `<modul>/src/test/java/<gleiches Paket>`.

## Bekannte Baustellen (nicht ungefragt umbauen, aber bei Änderungen berücksichtigen)
- `Betrag` nutzt `double` statt `BigDecimal`, deshalb drohen Rundungsfehler bei Geldbeträgen.
- Zugangsdaten stehen fest in `application.properties` und `compose.yml` (`root/root`, Keycloak `admin/admin`).
- `/actuator/**` ist öffentlich und `management.endpoints.web.exposure.include=*` ist gesetzt.
- `spring.json.trusted.packages=*` und `ddl-auto=update` laufen parallel zu Flyway.
- `NoGirokontoFoundException` liefert 500 statt 404. Es wird `System.out` statt eines Loggers verwendet.
- Fast keine Tests (nur `admin-server` und Teile von `girokonto-service` und `zahlungs-service`).

## Claude-Werkzeuge in diesem Repo
- Agents (`.claude/agents/`): `java-reviewer`, `security-auditor`, `ddd-architect`, `test-engineer`
- Skills (`.claude/skills/`): `rest-endpoint`, `kafka-event`, `domain-aggregat`, `tests-schreiben`, `lokal-starten`
- Hook: Nach jeder Änderung an einer `.java`-Datei wird das betroffene Modul kompiliert (`.claude/hooks/compile-module.sh`).
