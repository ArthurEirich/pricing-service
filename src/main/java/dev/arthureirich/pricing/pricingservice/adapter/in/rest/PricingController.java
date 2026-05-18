package dev.arthureirich.pricing.pricingservice.adapter.in.rest;

import dev.arthureirich.pricing.pricingservice.domain.model.Instrument;
import dev.arthureirich.pricing.pricingservice.domain.model.Price;
import dev.arthureirich.pricing.pricingservice.domain.port.in.PriceReader;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/prices")
@RequiredArgsConstructor
public class PricingController {

   private final PriceReader priceReader;

   @GetMapping
   public ResponseEntity<Price> getPrice(
         @RequestParam String symbol,
         @RequestParam String currency) {
      return ResponseEntity.ok(priceReader.getPrice(new Instrument(symbol, currency)));
   }
}
