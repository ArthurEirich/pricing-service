package dev.arthureirich.pricing.pricingservice.adapter.out.dynamodb;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;

/**
 * DynamoDB Entity für Idempotenz-Check.
 * Jede erfolgreich verarbeitete messageId wird hier gespeichert.
 * Beim nächsten Mal: messageId bereits vorhanden → Message ignorieren.
 */
@DynamoDbBean
public class ProcessedMessage {

   private String messageId;
   private long processedAt;

   @DynamoDbPartitionKey
   public String getMessageId() {
      return messageId;
   }

   public void setMessageId(String messageId) {
      this.messageId = messageId;
   }

   public long getProcessedAt() {
      return processedAt;
   }

   public void setProcessedAt(long processedAt) {
      this.processedAt = processedAt;
   }
}
