package dev.arthureirich.pricing.pricingservice.adapter.out.pricefeed;

import dev.arthureirich.pricing.pricingservice.domain.model.Instrument;
import dev.arthureirich.pricing.pricingservice.domain.model.Price;
import dev.arthureirich.pricing.pricingservice.domain.port.out.PriceCachePort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Random;

@Slf4j
@Component
@RequiredArgsConstructor
public class PriceFeedPoller {

   private final PriceCachePort priceCachePort;
   private final Random random = new Random();

   private static final List<Instrument> INSTRUMENTS = List.of(
         new Instrument("GME", "USD"),
         new Instrument("BTC", "USD"),
         new Instrument("GOLD", "USD"),
         new Instrument("EUR", "USD")
   );

   @Scheduled(fixedRateString = "${pricing.feed.poll-interval-ms:5000}")
   public void poll() {
      log.info("Polling price feed...");
      INSTRUMENTS.forEach(instrument -> {
         BigDecimal price = randomPrice();
         priceCachePort.putPrice(new Price(instrument.symbol(), instrument.currency(), price));
         log.debug("Updated price: {}_{} = {}", instrument.symbol(), instrument.currency(), price);
      });
   }

   private BigDecimal randomPrice() {
      return BigDecimal.valueOf(10 + random.nextDouble() * 1000)
            .setScale(2, RoundingMode.HALF_UP);
   }
}
