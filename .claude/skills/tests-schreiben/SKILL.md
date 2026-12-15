---
name: tests-schreiben
description: Testmuster und Gradle-Befehle für Bank-Management – Unit-Tests für Domain/Service/Strategy/Listener, @WebMvcTest mit JWT, Repository-Tests, Mocking von KafkaTemplate und RestTemplate. Verwenden, wenn Tests geschrieben, erweitert oder repariert werden sollen.
---

# Tests schreiben

## Grundlagen
- Abhängigkeiten pro Service vorhanden: `spring-boot-starter-test` (JUnit 5, Mockito, AssertJ) und `spring-boot-starter-webmvc-test`.
- Je nach Bedarf in `<modul>/build.gradle` ergänzen:
  - `testImplementation 'org.springframework.security:spring-security-test'` für `jwt()`
  - `testImplementation 'org.springframework.kafka:spring-kafka-test'` für Embedded Kafka (nur bei echten Integrationstests)
  - `testRuntimeOnly 'com.h2database:h2'` für `@DataJpaTest`
- Ablage: `<modul>/src/test/java/<paket der Klasse>/<Klasse>Test.java`
- Ausführen: `./gradlew :<modul>:test` oder gezielt `./gradlew :<modul>:test --tests '*GirokontoServiceTest'`
- `kunden-service` setzt `--add-opens` für Tests in `build.gradle`. Bei Reflection-Fehlern in anderen Modulen dasselbe übernehmen.

## Muster 1: Domain (reines JUnit)
```java
class GirokontoTest {
    @Test
    void kontoauszugErhoehtKontostand() {
        var konto = new Girokonto(new IBAN("DE12345678901234567890"), new InhaberID("I-1"));
        konto.addKontoauszug(new Kontoauszug(konto.getIban(), LocalDate.now(), new Betrag(50.0), "Test"));
        assertThat(konto.getKontostand().betrag().wert()).isEqualTo(50.0);
    }
}
```
Die Konstruktoren von `Kontoauszug` und `IBAN` vorher prüfen. Es gelten die echten Signaturen im Code.

## Muster 2: Service mit Mockito
```java
@ExtendWith(MockitoExtension.class)
class GirokontoServiceTest {
    @Mock GirokontoRepository repository;
    @Mock GirokontoFactory factory;
    @InjectMocks GirokontoService service;

    @Test
    void findByIbanWirftWennKontoFehlt() {
        when(repository.findByIban(any())).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.findByIban("DE00"))
            .isInstanceOf(NoGirokontoFoundException.class);
    }
}
```

## Muster 3: Kafka-Producer und Strategy
`KafkaTemplate` mocken und das Senden verifizieren:
```java
@Mock KafkaTemplate<String, PaymentCompletedEvent> kafkaTemplate;
...
verify(kafkaTemplate).send(eq("payment-completed"), argThat(e -> e.getBetrag() == 50.0));
```
Strategies (`KartenPaymentStrategy`) direkt mit gemocktem Template instanziieren.

## Muster 4: Kafka-Listener
Handler-Methode direkt aufrufen (ohne Broker) und den Service-Aufruf verifizieren. Den Fall „unvollständiges Event“ ebenfalls testen (z. B. `PaymentRequestedListener` ohne Kartennummer und ohne Empfänger-IBAN, dann erfolgt kein Service-Aufruf).

## Muster 5: Controller mit @WebMvcTest
```java
@WebMvcTest(GirokontoController.class)
@Import(SecurityConfig.class) // nur wenn die echte Security mitgetestet werden soll
class GirokontoControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean GirokontoService service;
    @MockitoBean RestTemplate restTemplate;
    @MockitoBean KafkaTemplate<String, PaymentRequestedEvent> kafkaTemplate;
    @MockitoBean JwtDecoder jwtDecoder; // SecurityConfig definiert einen eigenen Decoder mit Keycloak-URL

    @Test
    void ohneTokenGibt401() throws Exception {
        mvc.perform(get("/api/girokonten")).andExpect(status().isUnauthorized());
    }

    @Test
    void mitTokenListetKonten() throws Exception {
        when(service.findAllGirokontos()).thenReturn(List.of());
        mvc.perform(get("/api/girokonten").with(jwt())).andExpect(status().isOk());
    }
}
```
- `@MockitoBean` (`org.springframework.test.context.bean.override.mockito`) ersetzt in Spring Boot 4 das alte `@MockBean`.
- Werte mit `@Value` (z. B. `kunden.service.url`) per `@TestPropertySource(properties = "kunden.service.url=http://test/")` setzen.

## Muster 6: Repository
`@DataJpaTest` mit H2, Flyway bei Bedarf über `spring.flyway.enabled=false` abschalten oder H2-kompatible Migrationen nutzen. Nur für eigene Queries wie `findByIbanWithKontoauszuege` lohnt sich das.

## Was nicht
- Kein `@SpringBootTest` für Unit-Logik, denn er versucht Postgres, Kafka und Keycloak zu erreichen.
- Keine Tests für triviale Getter und Setter.
