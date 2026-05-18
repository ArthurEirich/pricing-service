package dev.arthureirich.pricing.pricingservice.application.exception;

import dev.arthureirich.pricing.pricingservice.domain.model.Instrument;

public class PriceUnavailableException extends RuntimeException {
   public PriceUnavailableException(Instrument instrument) {
      super("Price unavailable for: " + instrument.symbol() + "_" + instrument.currency());
   }
}
