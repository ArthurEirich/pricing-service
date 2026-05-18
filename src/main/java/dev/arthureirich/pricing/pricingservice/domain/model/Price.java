package dev.arthureirich.pricing.pricingservice.domain.model;

import java.math.BigDecimal;

public record Price(String symbol, String currency, BigDecimal value, boolean stale) {
   // Convenience Constructor für frische Preise
   public Price(String symbol, String currency, BigDecimal value) {
      this(symbol, currency, value, false);
   }
}
