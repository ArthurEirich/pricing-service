package dev.arthureirich.pricing.pricingservice.application.service;

import dev.arthureirich.pricing.pricingservice.domain.model.Instrument;

public class PriceUnavailableException extends RuntimeException {
   public PriceUnavailableException(Instrument instrument) {
      super("Price unavailable for: " + instrument.symbol() + "_" + instrument.currency());
   }
}
