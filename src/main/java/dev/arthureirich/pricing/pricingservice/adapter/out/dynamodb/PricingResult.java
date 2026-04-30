package dev.arthureirich.pricing.pricingservice.adapter.out.dynamodb;

import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbBean;
import software.amazon.awssdk.enhanced.dynamodb.mapper.annotations.DynamoDbPartitionKey;

import java.math.BigDecimal;

/**
 * DynamoDB Entity für persistierte Preisergebnisse.
 * instrumentKey = "SYMBOL_CURRENCY" z.B. "BTC_USD"
 */
@DynamoDbBean
public class PricingResult {

   private String instrumentKey;
   private String symbol;
   private String currency;
   private BigDecimal value;
   private long updatedAt;

   @DynamoDbPartitionKey
   public String getInstrumentKey() {
      return instrumentKey;
   }

   public void setInstrumentKey(String instrumentKey) {
      this.instrumentKey = instrumentKey;
   }

   public String getSymbol() { return symbol; }
   public void setSymbol(String symbol) { this.symbol = symbol; }

   public String getCurrency() { return currency; }
   public void setCurrency(String currency) { this.currency = currency; }

   public BigDecimal getValue() { return value; }
   public void setValue(BigDecimal value) { this.value = value; }

   public long getUpdatedAt() { return updatedAt; }
   public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }
}
