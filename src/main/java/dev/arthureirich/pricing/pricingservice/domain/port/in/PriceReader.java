package dev.arthureirich.pricing.pricingservice.domain.port.in;

import dev.arthureirich.pricing.pricingservice.domain.model.Instrument;
import dev.arthureirich.pricing.pricingservice.domain.model.Price;

public interface PriceReader {
   Price getPrice(Instrument instrument);
}
