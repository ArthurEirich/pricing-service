# Arthur Eirich – Aktueller Kontext

## Persönliches
- Arthur Eirich, 37, Senior Java Backend Engineer bei adesso SE Nürnberg seit Jan 2022
- Geboren in Astana (Kasachstan), 2003 nach Würzburg
- Frau (Niederlassungserlaubnis DE, kein EU-Pass), Tochter (11)
- **Ziel: Auswanderung nach Zürich** — Lebensqualität, Natur, Steuern, Volksentscheide
- Prozess: Arbeitsvertrag CH → B-Ausweis → Familiennachzug → Umzug
- Spricht: Deutsch (Muttersprache), Russisch (Muttersprache), Englisch (C1)

## Bewerbungsstatus

| Firma | Stelle | Status |
|-------|--------|--------|
| **adesso Zürich** | Senior Software Engineer Java | ✅ **Fachgespräch 04.05 um 11:00 Uhr** |
| **mimacom ag** | Senior Java/Spring Engineer | ✅ **Kennenlerngespräch 04.05 ab 14:00 Uhr** |
| Swisscom | Development Engineer CCM | ⏳ Abgeschickt 10.04, keine Antwort |
| SIX Group debiX | Senior Software Engineer | ❌ Absage |
| Julius Bär | Senior Java Developer | ❌ Absage |
| atolls Berlin (3x) | Senior Java | ❌ Absage |

## adesso Zürich – Fachgespräch 04.05 11:00
- Interner Transfer von adesso DE nach adesso Zürich
- Gespräch mit Vanessa Kasperczyk (Senior Recruiter)
- Fokus: Projekterfahrung der letzten Jahre (STAR-Methode)
- Gehalt: CHF 130.000 — keine Verhandlungsbereitschaft signalisieren
- Stärkste Stories: OpenSearch eigeninitiativ eingeführt, OAuth Server, Kosteneinziehung Modernisierung

## mimacom – Kennenlerngespräch 04.05 14:00
- Kontakt: Thilo Elst (Interim Recruiter)
- Stack: Java, Spring Boot, Kotlin, Kafka, Elastic, Kubernetes, Azure
- Kununu: 4.2 Sterne, 50% Weiterempfehlung (letzten 2 Jahre) — Bern-Standort problematischer als Zürich
- Risiko: Führungswechsel 2024/2025, Berner Staatsprojekte machen unzufrieden

## Technisches Profil
**Stack:** Java 21/25, Spring Boot 3/4, Spring Reactive/WebFlux, GraphQL Federation, Kubernetes/OpenShift, Docker, GitLab CI/CD, PostgreSQL/MySQL/Oracle/MongoDB, DynamoDB, OpenSearch/Elasticsearch, Kafka, Keycloak/OAuth2, JUnit 5/6, Testcontainers, Angular, React (privat), TypeScript, Tailwind CSS, AWS, Resilience4j, Caffeine, Claude Code (täglich)

**Zertifikate:** PSM I (Scrum.org), ISTQB CTFL (Certible)

## AWS Pricing Service Projekt
**GitHub:** https://github.com/ArthurEirich/pricing-service
**Zweck:** Lernprojekt + Bewerbungsartefakt (Thema: High Load / High Availability)

### Interview-Satz
> „Ich habe einen Pricing-ähnlichen Service mit hexagonaler Architektur gebaut, Idempotenz und DLQ-Verhalten mit Integrationstests (Testcontainers + LocalStack) verifiziert, und Circuit Breaker-Verhalten unter verschiedenen Fehlerzuständen automatisiert getestet."

### Aktueller Stand
✅ Domain (Instrument, Price, PriceEvent) — 3 Records, kein Framework-Import  
✅ Hexagonale Architektur (Ports & Adapters) — PriceReader, PriceCachePort, PriceEventPort  
✅ PriceFeedPoller (@Scheduled, 5s) — 4 Instrumente: GME/USD, BTC/USD, GOLD/USD, EUR/USD  
✅ SQS Producer (Retry + Exponential Backoff, DataFeedInterruptedException)  
✅ SQS Consumer (@SqsListener)  
✅ Caffeine Cache (TTL 60s, maximumSize=500)  
✅ DynamoDB Persistenz (pricing-results Tabelle, Partition Key: instrumentKey)  
✅ Idempotenz (processed-messages Tabelle, Partition Key: messageId)  
✅ Circuit Breaker (Resilience4j, DynamoDB-Calls, 50% Threshold, 5 Min-Calls)  
✅ GlobalExceptionHandler (503, generische Message — Information Disclosure verhindert)  
✅ LocalStack (docker-compose, Init-Script legt Queues + Tabellen an)  
✅ Spring AOP (für Resilience4j @CircuitBreaker)  
✅ Integrationstests (5 Szenarien mit Testcontainers + LocalStack):
  - Scenario 1: Happy Path — SQS → Cache → DynamoDB → HTTP 200
  - Scenario 2: Circuit Breaker öffnet und erholt sich
  - Scenario 3: Idempotenz-Verlust wenn CB OPEN (dokumentiertes Verhalten)
  - Scenario 4: Message landet in DLQ nach maxReceiveCount=2
  - Scenario 5: HTTP 503 bei Cache-Miss (generische Antwort)

### Noch offen
- [ ] k6 Load Test
- [ ] Terraform (AWS-Ressourcen als IaC)
- [ ] Outbox Pattern (erwähnen im Interview, nicht implementiert)

### Tech Stack
Java 25 + Spring Boot 4.0.6, AWS SQS, AWS DynamoDB, Caffeine Cache, Resilience4j, Testcontainers, Docker + docker-compose, k6 (geplant), Terraform (geplant)

> **Hinweis:** LocalStack lädt SNS und CloudWatch im docker-compose hoch, aber beide sind im Code noch nicht genutzt.

### Architektur-Prinzip
Hexagonale Architektur — Domain kennt keine Technologie. Ports definieren Anforderungen. Adapter implementieren sie. Dependency-Pfeil zeigt immer nach innen zur Domain.

### Paketstruktur (Kurzübersicht)
```
adapter/in/rest/       — PricingController, GlobalExceptionHandler
adapter/in/sqs/        — SqsPriceEventConsumer
adapter/out/cache/     — CaffeinePriceCacheAdapter
adapter/out/dynamodb/  — DynamoDbPricingAdapter, ProcessedMessage, PricingResult
adapter/out/pricefeed/ — PriceFeedPoller
adapter/out/sqs/       — SqsPriceEventProducer
application/exception/ — DataFeedInterruptedException, PriceUnavailableException
application/service/   — PricingService
config/                — DynamoDbConfig
domain/model/          — Instrument, Price, PriceEvent
domain/port/in/        — PriceReader
domain/port/out/       — PriceCachePort, PriceEventPort
```

### Wichtige Design-Entscheidungen
- **SQS statt Kafka** — Free Tier, gleiche Konzepte (At-Least-Once, DLQ, Consumer)
- **DynamoDB statt PostgreSQL** — skaliert horizontal, kein Schema
- **Caffeine statt ElastiCache** — Free Tier, gleiche Konzepte
- **Finanzdaten NICHT cachen** — immer frisch aus DB (Domänen-Prinzip)
- **Generische 503-Response** — Information Disclosure vermeiden
- **DataFeedInterruptedException intern**, PriceUnavailableException extern — gleiche HTTP-Response
- **CB-Fallback bei isAlreadyProcessed() gibt false zurück** — lieber doppelt verarbeiten als skippen

### HA-Prinzipien im Projekt
1. Idempotenz — At-Least-Once Delivery, messageId-Check in DynamoDB
2. Dead Letter Queue — maxReceiveCount=2, Redelivery über SQS
3. Circuit Breaker — Resilience4j, DynamoDB geschützt, 10s Open-State
4. Caching — Caffeine, TTL 60s, maximumSize 500
5. Retry + Backoff — SQS Producer, 4 Versuche, 500ms Start, 2x Multiplikator
6. Stateless Design — horizontal skalierbar

## Nächste Schritte
- [ ] 04.05 11:00 — adesso Zürich Fachgespräch
- [ ] 04.05 14:00 — mimacom Kennenlerngespräch
- [ ] k6 Load Test schreiben
- [ ] Terraform AWS-Ressourcen definieren
- [ ] Swisscom Rückmeldung abwarten