package dev.arthureirich.pricing.pricingservice.domain.port.out;

import dev.arthureirich.pricing.pricingservice.domain.model.Instrument;
import dev.arthureirich.pricing.pricingservice.domain.model.Price;

import java.util.Optional;

public interface PriceCachePort {
   Optional<Price> getPrice(Instrument instrument);
   void putPrice(Price price);
}
