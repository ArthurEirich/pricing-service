package dev.arthureirich.pricing.pricingservice.application.service;

import dev.arthureirich.pricing.pricingservice.application.exception.PriceUnavailableException;
import dev.arthureirich.pricing.pricingservice.domain.model.Instrument;
import dev.arthureirich.pricing.pricingservice.domain.model.Price;
import dev.arthureirich.pricing.pricingservice.domain.port.in.PriceReader;
import dev.arthureirich.pricing.pricingservice.domain.port.out.PriceCachePort;
import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PricingService implements PriceReader {

   private final PriceCachePort priceCachePort;

   @Override
   public Price getPrice(Instrument instrument) {
      return priceCachePort
            .getPrice(instrument)
            .orElseThrow(() -> new PriceUnavailableException(instrument));
   }
}
