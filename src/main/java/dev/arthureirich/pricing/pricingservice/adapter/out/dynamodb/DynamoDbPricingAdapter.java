package dev.arthureirich.pricing.pricingservice.adapter.out.dynamodb;

import dev.arthureirich.pricing.pricingservice.domain.model.Price;
import dev.arthureirich.pricing.pricingservice.domain.model.PriceEvent;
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
      this.processedMessagesTable = dynamoDbEnhancedClient.table(processedMessagesTableName, TableSchema.fromBean(ProcessedMessage.class));
      this.pricingResultsTable = dynamoDbEnhancedClient.table(pricingResultsTableName, TableSchema.fromBean(PricingResult.class));
   }

   /**
    * Idempotenz-Check: wurde diese messageId bereits verarbeitet?
    */
   public boolean isAlreadyProcessed(String messageId) {
      Key key = Key.builder().partitionValue(messageId).build();
      return processedMessagesTable.getItem(key) != null;
   }

   /**
    * Nach erfolgreicher Verarbeitung: messageId als verarbeitet markieren.
    */
   public void markAsProcessed(String messageId) {
      ProcessedMessage msg = new ProcessedMessage();
      msg.setMessageId(messageId);
      msg.setProcessedAt(System.currentTimeMillis());
      processedMessagesTable.putItem(msg);
      log.debug("Marked messageId as processed: {}", messageId);
   }

   /**
    * Preisergebnis persistieren.
    */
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
}
