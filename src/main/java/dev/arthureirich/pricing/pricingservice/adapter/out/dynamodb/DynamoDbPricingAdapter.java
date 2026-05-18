package dev.arthureirich.pricing.pricingservice.adapter.out.dynamodb;

import dev.arthureirich.pricing.pricingservice.domain.model.PriceEvent;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbTable;
import software.amazon.awssdk.enhanced.dynamodb.Key;
import software.amazon.awssdk.enhanced.dynamodb.TableSchema;

/**
 * DynamoDB Adapter — zwei Verantwortlichkeiten:
 * 1. Idempotenz: bereits verarbeitete messageIds tracken
 * 2. Persistenz: Preisergebnisse speichern
 *
 * Circuit Breaker schützt vor Cascading Failures wenn DynamoDB nicht erreichbar ist.
 * Bei Fehlerrate > 50% → OPEN → Fallback-Verhalten → nach 10s HALF_OPEN → Test → CLOSED
 */
@Slf4j
@Component
public class DynamoDbPricingAdapter {

   private final DynamoDbTable<ProcessedMessage> processedMessagesTable;
   private final DynamoDbTable<PricingResult> pricingResultsTable;

   public DynamoDbPricingAdapter(
         DynamoDbEnhancedClient dynamoDbEnhancedClient,
         @Value("${pricing.dynamodb.processed-messages-table}") String processedMessagesTableName,
         @Value("${pricing.dynamodb.pricing-results-table}") String pricingResultsTableName
   ) {
      this.processedMessagesTable = dynamoDbEnhancedClient.table(
            processedMessagesTableName, TableSchema.fromBean(ProcessedMessage.class));
      this.pricingResultsTable = dynamoDbEnhancedClient.table(
            pricingResultsTableName, TableSchema.fromBean(PricingResult.class));
   }

   /**
    * Idempotenz-Check: wurde diese messageId bereits verarbeitet?
    * Fallback: false — im Zweifel verarbeiten (besser doppelt als gar nicht)
    */
   @CircuitBreaker(name = "dynamodb", fallbackMethod = "isAlreadyProcessedFallback")
   public boolean isAlreadyProcessed(String messageId) {
      Key key = Key.builder().partitionValue(messageId).build();
      return processedMessagesTable.getItem(key) != null;
   }

   public boolean isAlreadyProcessedFallback(String messageId, Exception e) {
      log.warn("Circuit Breaker OPEN — isAlreadyProcessed fallback for messageId: {}. Cause: {}",
            messageId, e.getMessage());
      // Im Fallback: false zurückgeben — Message lieber doppelt verarbeiten als verlieren
      return false;
   }

   /**
    * Nach erfolgreicher Verarbeitung: messageId als verarbeitet markieren.
    * Fallback: nur loggen — Idempotenz-Garantie geht verloren, aber Service läuft weiter
    */
   @CircuitBreaker(name = "dynamodb", fallbackMethod = "markAsProcessedFallback")
   public void markAsProcessed(String messageId) {
      ProcessedMessage msg = new ProcessedMessage();
      msg.setMessageId(messageId);
      msg.setProcessedAt(System.currentTimeMillis());
      processedMessagesTable.putItem(msg);
      log.debug("Marked messageId as processed: {}", messageId);
   }

   public void markAsProcessedFallback(String messageId, Exception e) {
      log.error("Circuit Breaker OPEN — could not mark messageId as processed: {}. " +
            "Idempotency guarantee lost! Cause: {}", messageId, e.getMessage());
   }

   /**
    * Preisergebnis persistieren.
    * Fallback: nur loggen — Cache hat noch den Wert, kein kritischer Fehler
    */
   @CircuitBreaker(name = "dynamodb", fallbackMethod = "savePricingResultFallback")
   public void savePricingResult(PriceEvent event) {
      PricingResult result = new PricingResult();
      result.setInstrumentKey(event.symbol() + "_" + event.currency());
      result.setSymbol(event.symbol());
      result.setCurrency(event.currency());
      result.setValue(event.value());
      result.setUpdatedAt(System.currentTimeMillis());
      pricingResultsTable.putItem(result);
      log.debug("Saved pricing result: {}_{} = {}", event.symbol(), event.currency(), event.value());
   }

   public void savePricingResultFallback(PriceEvent event, Exception e) {
      log.error("Circuit Breaker OPEN — could not persist pricing result: {}_{} = {}. " +
            "Cache still updated. Cause: {}", event.symbol(), event.currency(), event.value(), e.getMessage());
   }
}
