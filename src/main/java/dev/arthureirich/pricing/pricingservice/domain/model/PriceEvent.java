package dev.arthureirich.pricing.pricingservice.domain.model;

import java.math.BigDecimal;

/**
 * DTO das als SQS Message serialisiert wird.
 * Enthält alle Daten die der Consumer braucht um den Cache zu befüllen.
 */
public record PriceEvent(
      String messageId,   // Für Idempotenz-Check
      String symbol,
      String currency,
      BigDecimal value
) {
   public Price toPrice() {
      return new Price(symbol, currency, value);
   }
}
