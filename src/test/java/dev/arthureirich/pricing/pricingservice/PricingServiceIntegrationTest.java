package dev.arthureirich.pricing.pricingservice;

import dev.arthureirich.pricing.pricingservice.adapter.out.cache.CaffeinePriceCacheAdapter;
import dev.arthureirich.pricing.pricingservice.adapter.out.dynamodb.DynamoDbPricingAdapter;
import dev.arthureirich.pricing.pricingservice.domain.model.Instrument;
import dev.arthureirich.pricing.pricingservice.domain.model.Price;
import dev.arthureirich.pricing.pricingservice.domain.model.PriceEvent;
import dev.arthureirich.pricing.pricingservice.domain.port.out.PriceCachePort;
import io.awspring.cloud.sqs.operations.SqsTemplate;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.localstack.LocalStackContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.*;
import software.amazon.awssdk.services.sqs.SqsAsyncClient;
import software.amazon.awssdk.services.sqs.model.*;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration Tests — 5 Szenarien
 * pom.xml benötigt (test scope):
 *   org.testcontainers:localstack
 *   org.awaitility:awaitility
 *   org.springframework.boot:spring-boot-testcontainers
 */
@SpringBootTest(
      webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
      // Poller deaktivieren — Tests senden Events selbst kontrolliert
      properties = "pricing.feed.poll-interval-ms=9999999"
)
@AutoConfigureMockMvc
@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)   // @BeforeAll ohne static + @Autowired
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PricingServiceIntegrationTest {

   // ─── LocalStack Container (einmal pro Klasse) ───────────────────────────
   @Container
   static LocalStackContainer localStack;

   static {
      localStack = new LocalStackContainer(
            // bewusst localstack:3.4 nehmen, weil neuere Versionen auth token verlangen
            DockerImageName.parse("localstack/localstack:3.4"))
            .withServices("sqs", "dynamodb");
      localStack.start(); // explizit starten — nicht auf @Testcontainers warten
   }

   @DynamicPropertySource
   static void configure(DynamicPropertyRegistry r) {
      r.add("pricing.dynamodb.endpoint", () -> localStack.getEndpoint().toString());
      r.add("spring.cloud.aws.sqs.endpoint", () -> localStack.getEndpoint().toString());
      r.add("spring.cloud.aws.credentials.access-key", () -> "test");
      r.add("spring.cloud.aws.credentials.secret-key", () -> "test");
      r.add("spring.cloud.aws.region.static", () -> "eu-central-1");
   }

   // ─── Beans ──────────────────────────────────────────────────────────────
   @Autowired
   SqsTemplate sqsTemplate;
   @Autowired
   PriceCachePort cache;
   @Autowired
   DynamoDbPricingAdapter dynamoDbAdapter;
   @Autowired
   CircuitBreakerRegistry cbRegistry;
   @Autowired
   SqsAsyncClient sqsClient;
   @Autowired
   DynamoDbClient dynamoDbClient;
   @Autowired
   MockMvc mockMvc;

   // Spy: einzelne Methoden überschreibbar, Rest bleibt real
   @MockitoSpyBean CaffeinePriceCacheAdapter cacheSpy;

   // ─── Infrastruktur-Setup ─────────────────────────────────────────────────
   @BeforeAll
   void createInfrastructure() {

      // 1. Tabellen ZUERST — Listener kann sofort konsumieren sobald Queue da ist
      deleteTableAndWait("processed-messages");
      deleteTableAndWait("pricing-results");
      createTableAndWait("processed-messages", "messageId");
      createTableAndWait("pricing-results",    "instrumentKey");

      // 2. Queues danach — ab jetzt können Messages ankommen, Tabellen existieren bereits
      deleteQueueIfExists("pricing-queue");
      deleteQueueIfExists("pricing-dlq");

      createQueueAndWait("pricing-dlq", Map.of());

      String dlqArn = sqsClient.getQueueAttributes(
            GetQueueAttributesRequest.builder()
                  .queueUrl(sqsClient.getQueueUrl(
                        GetQueueUrlRequest.builder().queueName("pricing-dlq").build()
                  ).join().queueUrl())
                  .attributeNames(QueueAttributeName.QUEUE_ARN)
                  .build()
      ).join().attributes().get(QueueAttributeName.QUEUE_ARN);

      createQueueAndWait("pricing-queue", Map.of(
            QueueAttributeName.REDRIVE_POLICY,
            "{\"deadLetterTargetArn\":\"" + dlqArn + "\",\"maxReceiveCount\":\"2\"}",
            QueueAttributeName.VISIBILITY_TIMEOUT, "2"
      ));
   }

   // ─── Private Helper ──────────────────────────────────────────────────────

   private void deleteQueueIfExists(String queueName) {
      String url;
      try {
         url = sqsClient.getQueueUrl(
               GetQueueUrlRequest.builder().queueName(queueName).build()
         ).join().queueUrl();
      } catch (Exception _) {
         return; // Queue existiert nicht — fertig
      }

      // Queue existiert — löschen
      sqsClient.deleteQueue(
            DeleteQueueRequest.builder().queueUrl(url).build()
      ).join();

      // Warten bis wirklich weg
      await().atMost(15, TimeUnit.SECONDS).until(() -> {
         try {
            sqsClient.getQueueUrl(
                  GetQueueUrlRequest.builder().queueName(queueName).build()
            ).join();
            return false;
         } catch (Exception _) {
            return true;
         }
      });
   }

   private void createQueueAndWait(String queueName, Map<QueueAttributeName, String> attributes) {
      sqsClient.createQueue(CreateQueueRequest.builder()
            .queueName(queueName)
            .attributes(attributes)
            .build()
      ).join();

      // Warten bis Queue tatsächlich erreichbar ist
      await().atMost(10, TimeUnit.SECONDS).until(() -> {
         try {
            sqsClient.getQueueUrl(
                  GetQueueUrlRequest.builder()
                        .queueName(queueName)
                        .build()
            ).join();
            return true;
         } catch (Exception _) {
            return false;
         }
      });
   }

   private void deleteTableAndWait(String tableName) {
      try {
         dynamoDbClient.describeTable(
               DescribeTableRequest.builder().tableName(tableName).build());
      } catch (Exception _) {
         return; // Tabelle existiert nicht — fertig
      }

      // Tabelle existiert — löschen
      dynamoDbClient.deleteTable(
            DeleteTableRequest.builder().tableName(tableName).build());

      // Warten bis wirklich weg
      dynamoDbClient.waiter().waitUntilTableNotExists(
            DescribeTableRequest.builder().tableName(tableName).build());
   }

   private void createTableAndWait(String tableName, String keyName) {
      dynamoDbClient.createTable(CreateTableRequest.builder()
            .tableName(tableName)
            .attributeDefinitions(AttributeDefinition.builder()
                  .attributeName(keyName)
                  .attributeType(ScalarAttributeType.S)
                  .build())
            .keySchema(KeySchemaElement.builder()
                  .attributeName(keyName)
                  .keyType(KeyType.HASH)
                  .build())
            .billingMode(BillingMode.PAY_PER_REQUEST)
            .build());
      dynamoDbClient.waiter().waitUntilTableExists(
            DescribeTableRequest.builder()
                  .tableName(tableName)
                  .build());
   }

   @BeforeEach
   void resetState() {
      // CB und Spy vor jedem Test in Ausgangszustand
      cbRegistry.circuitBreaker("dynamodb").reset();
      reset(cacheSpy);
   }

   // ═══════════════════════════════════════════════════════════════════════
   // Szenario 1 — Sunny Case: alles läuft sauber durch
   // ═══════════════════════════════════════════════════════════════════════
   @Test @Order(1)
   void scenario1_happyPath() {
      PriceEvent event = new PriceEvent(
            UUID.randomUUID().toString(), "BTC", "USD", new BigDecimal("65000.00")
      );

      sqsTemplate.send("pricing-queue", event);

      await().atMost(10, TimeUnit.SECONDS).untilAsserted(() -> {

         // Cache befüllt
         Optional<Price> cached = cache.getPrice(new Instrument("BTC", "USD"));
         assertThat(cached).isPresent();
         assertThat(cached.get().value()).isEqualByComparingTo(new BigDecimal("65000.00"));

         // messageId in DynamoDB (Idempotenz-Marker gesetzt)
         assertThat(dynamoDbAdapter.isAlreadyProcessed(event.messageId())).isTrue();

         // HTTP-Endpoint antwortet korrekt
         mockMvc.perform(get("/api/v1/prices")
                     .param("symbol", "BTC")
                     .param("currency", "USD"))
               .andExpect(status().isOk())
               .andExpect(jsonPath("$.value").value(65000.00));
      });
   }

   // ═══════════════════════════════════════════════════════════════════════
   // Szenario 2 — Circuit Breaker: OPEN → Fallback greift → Erholung
   // ═══════════════════════════════════════════════════════════════════════
   @Test @Order(2)
   void scenario2_circuitBreakerOpensAndRecovers() {
      CircuitBreaker cb = cbRegistry.circuitBreaker("dynamodb");

      // CB gewaltsam öffnen (simuliert: DynamoDB nicht erreichbar)
      cb.transitionToOpenState();
      assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);

      PriceEvent event = new PriceEvent(
            UUID.randomUUID().toString(), "GME", "USD", new BigDecimal("15.00"));
      sqsTemplate.send("pricing-queue", event);

      await().atMost(10, TimeUnit.SECONDS).untilAsserted(() -> {
         // Cache wird TROTZDEM befüllt — Fallback betrifft nur DynamoDB-Calls
         assertThat(cache.getPrice(new Instrument("GME", "USD"))).isPresent();

         // messageId NICHT persistiert — markAsProcessedFallback() loggt nur
         // isAlreadyProcessedFallback() gibt false zurück → kein Eintrag in processed-messages
         assertThat(dynamoDbAdapter.isAlreadyProcessed(event.messageId())).isFalse();
      });

      // ── Erholung: HALF_OPEN → 3 CB-Test-Calls → CLOSED ─────────────────
      cb.transitionToHalfOpenState();

      // Eine Message schickt 3 DynamoDB-Calls aus (isAlreadyProcessed + save + mark)
      // → reicht für permitted-number-of-calls-in-half-open-state: 3 → CLOSED
      PriceEvent recoveryEvent = new PriceEvent(
            UUID.randomUUID().toString(), "GOLD", "USD", new BigDecimal("2000.00"));
      sqsTemplate.send("pricing-queue", recoveryEvent);

      await().atMost(15, TimeUnit.SECONDS).untilAsserted(() -> {
         // Jetzt wieder persistiert → CB erfolgreich erholt
         assertThat(dynamoDbAdapter.isAlreadyProcessed(recoveryEvent.messageId())).isTrue();
         assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
      });
   }

   // ═══════════════════════════════════════════════════════════════════════
   // Szenario 3 — Schluckauf: Idempotenz nicht garantiert bei CB OPEN
   // ═══════════════════════════════════════════════════════════════════════
   @Test @Order(3)
   void scenario3_idempotencyNotGuaranteedWhenCbOpen() throws Exception {
      // Mit CB OPEN: isAlreadyProcessed() gibt immer false zurück (Fallback)
      // → dieselbe messageId wird doppelt verarbeitet
      cbRegistry.circuitBreaker("dynamodb").transitionToOpenState();

      String sharedId = UUID.randomUUID().toString();
      PriceEvent original   = new PriceEvent(sharedId, "EUR", "USD", new BigDecimal("1.08"));
      PriceEvent duplicate  = new PriceEvent(sharedId, "EUR", "USD", new BigDecimal("1.99")); // selbe ID, anderer Wert

      sqsTemplate.send("pricing-queue", original);
      sqsTemplate.send("pricing-queue", duplicate);

      await().atMost(10, TimeUnit.SECONDS).untilAsserted(() -> {
         // Beide Messages wurden verarbeitet — letzter Wert "gewinnt" im Cache
         // (nicht-deterministisches Ergebnis: 1.08 oder 1.99)
         assertThat(cache.getPrice(new Instrument("EUR", "USD"))).isPresent();
      });

      // ── Nach Reset: Idempotenz wiederhergestellt ─────────────────────────
      cbRegistry.circuitBreaker("dynamodb").reset();

      String cleanId = UUID.randomUUID().toString();
      PriceEvent first  = new PriceEvent(cleanId, "EUR", "USD", new BigDecimal("1.10"));
      PriceEvent second = new PriceEvent(cleanId, "EUR", "USD", new BigDecimal("9.99")); // Duplikat → soll ignoriert werden

      sqsTemplate.send("pricing-queue", first);
      // Warten bis first verarbeitet und messageId persistiert
      await().atMost(10, TimeUnit.SECONDS)
            .until(() -> dynamoDbAdapter.isAlreadyProcessed(cleanId));

      sqsTemplate.send("pricing-queue", second);
      Thread.sleep(2000); // kurz warten

      // Zweite Message wurde durch Idempotenz-Check blockiert → Preis bleibt 1.10
      assertThat(cache.getPrice(new Instrument("EUR", "USD"))).isPresent();
      assertThat(cache.getPrice(new Instrument("EUR", "USD")).get().value())
            .isEqualByComparingTo(new BigDecimal("1.10"));
   }

   // ═══════════════════════════════════════════════════════════════════════
   // Szenario 4 — Message verloren: Exception im Consumer → DLQ
   // ═══════════════════════════════════════════════════════════════════════
   @Test @Order(4)
   void scenario4_messageLandedInDlq() {
      // putPrice() wirft → Exception propagiert bis @SqsListener (kein CB, kein try-catch)
      // → SQS markiert Message als nicht verarbeitet → redeliver nach VisibilityTimeout (2s)
      // → nach maxReceiveCount=2 → DLQ
      doThrow(new RuntimeException("forced cache failure — testing DLQ routing"))
            .when(cacheSpy).putPrice(any());

      PriceEvent event = new PriceEvent(
            UUID.randomUUID().toString(), "BTC", "USD", new BigDecimal("70000"));
      sqsTemplate.send("pricing-queue", event);

      // 2 Versuche × 2s VisibilityTimeout + Puffer = ca. 10s
      await().atMost(20, TimeUnit.SECONDS).untilAsserted(() -> {
         String dlqUrl = sqsClient.getQueueUrl(
               GetQueueUrlRequest.builder().queueName("pricing-dlq").build()
         ).join().queueUrl();

         ReceiveMessageResponse dlqMessages = sqsClient.receiveMessage(
               ReceiveMessageRequest.builder()
                     .queueUrl(dlqUrl)
                     .maxNumberOfMessages(1)
                     .build()
         ).join();

         assertThat(dlqMessages.messages()).hasSize(1);
         assertThat(dlqMessages.messages().getFirst().body()).contains("BTC");
      });
   }

   // ═══════════════════════════════════════════════════════════════════════
   // Szenario 5 — Es hat gar nicht funktioniert: HTTP 503 nach außen
   // ═══════════════════════════════════════════════════════════════════════
   @Test @Order(5)
   void scenario5_http503OnCacheMiss() throws Exception {
      // Kein PriceEvent für dieses Instrument → Cache leer → PriceUnavailableException
      mockMvc.perform(get("/api/v1/prices")
                  .param("symbol", "UNKNOWN")
                  .param("currency", "USD"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.error").value("Price temporarily unavailable"))
            .andExpect(jsonPath("$.message").value("Please retry shortly"));

      // Gleiches Ergebnis bei DataFeedInterruptedException (SQS down):
      // GlobalExceptionHandler mappt BEIDE auf dieselbe generische 503-Response
      // → Caller kann intern nicht unterscheiden ob Feed down oder Cache kalt
   }
}
