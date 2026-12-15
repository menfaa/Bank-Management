---
name: lokal-starten
description: Bank-Management lokal starten und manuell testen – docker compose, Keycloak-Token holen, .http-Dateien, Swagger, Actuator/Admin-Server, typische Startfehler (Kafka, Keycloak-Issuer, DB). Verwenden, wenn die Anwendung gestartet, ausprobiert oder ein Laufzeitfehler untersucht werden soll.
---

# Lokal starten und testen

## Voraussetzungen
- JDK 17 (`java -version`, sonst ist `JAVA_HOME` für `./gradlew` nicht gesetzt)
- Docker Desktop mit `docker compose`

## Start
```bash
./gradlew clean build -x test     # Jars bauen (compose baut daraus die Images)
docker compose up --build -d
docker compose ps
docker compose logs -f girokonto-service
```

| Dienst | URL |
|---|---|
| girokonto-service | http://localhost:9000 (Swagger: `/swagger-ui.html`) |
| kunden-service | http://localhost:9001 |
| zahlungs-service | http://localhost:9002 |
| admin-server | http://localhost:8085 |
| Keycloak | http://localhost:8081 (Realm `myRealm`) |
| Kafka (Host) | localhost:9092 |
| Postgres | girokonto 5432, kunden 5433, zahlung 5434, keycloak 5435, admin 5436 |

## Token holen
```bash
curl -s -X POST http://localhost:8081/realms/myRealm/protocol/openid-connect/token \
  -d grant_type=password -d client_id=girokonto-service -d username=<user> -d password=<pass>
```
In den `.http`-Dateien (VS Code REST Client) das Token per Variable weitergeben, statt JWTs fest hineinzukopieren:
```http
# @name login
POST http://localhost:8081/realms/myRealm/protocol/openid-connect/token
Content-Type: application/x-www-form-urlencoded

grant_type=password&client_id=girokonto-service&username=admin&password=admin

###
@token = {{login.response.body.access_token}}
GET http://localhost:9000/api/girokonten
Authorization: Bearer {{token}}
```
Wichtig: Niemals echte Tokens in Dateien schreiben oder committen. Sie enthalten Name und E-Mail des Nutzers.

## Typischer Testablauf (Zahlung)
1. Inhaber anlegen (`kunde.http`)
2. Girokonto anlegen (`girokonto.http`, POST `/api/girokonten`). Der girokonto-service fragt dabei den kunden-service.
3. Kartenzahlung auslösen: POST `/api/girokonten/{iban}/kartenpayment`
4. Nach kurzer Zeit erscheint der Kontoauszug: GET `/api/girokonten/kontoauszuege/{iban}`
5. Ablauf in den Logs verfolgen: `docker compose logs -f girokonto-service zahlungs-service`

## Typische Fehler
| Symptom | Ursache / Lösung |
|---|---|
| 401 trotz Token | Issuer stimmt nicht: Das Token muss über `localhost:8081` geholt werden, weil `SecurityConfig` den Issuer `http://localhost:8081/realms/myRealm` fest erwartet. Ein abgelaufenes Token (5 min) neu holen. |
| `Connection to kafka:9093 refused` | Kafka noch nicht bereit. `docker compose restart <service>`. Beim Start außerhalb von Docker `KAFKA_BOOTSTRAP_SERVERS=localhost:9092` setzen. |
| Listener bekommt `LinkedHashMap` / ClassCastException | Typ-Alias fehlt in `KafkaConfig` des Empfängers (Skill `kafka-event`). |
| `UnknownHostException: girokonto-db` beim `bootRun` | Außerhalb von Docker `SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/girokonto` setzen. |
| Flyway `checksum mismatch` | Eine bestehende Migration wurde geändert. Änderung rückgängig machen und eine neue Migration anlegen. |
| Service fehlt im Admin-Server | `spring.boot.admin.client.url` und Netzwerk prüfen, `docker compose logs admin-server`. |

## Stoppen
`docker compose down` (Daten bleiben in Volumes) bzw. `docker compose down -v` (löscht alle DB-Daten, vorher nachfragen!).
