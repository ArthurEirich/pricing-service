package dev.arthureirich.pricing.pricingservice.adapter.out.pricefeed;

import dev.arthureirich.pricing.pricingservice.domain.model.Instrument;
import dev.arthureirich.pricing.pricingservice.domain.model.PriceEvent;
import dev.arthureirich.pricing.pricingservice.domain.port.out.PriceEventPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Simuliert einen externen Preisfeed.
 * Produziert alle X ms einen PriceEvent pro Instrument und schickt ihn auf SQS.
 * Der SqsPriceEventConsumer verarbeitet die Events asynchron.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PriceFeedPoller {

   private final PriceEventPort priceEventPort;
   private final Random random = new Random();

   private static final List<Instrument> INSTRUMENTS = List.of(
         new Instrument("GME", "USD"),
         new Instrument("BTC", "USD"),
         new Instrument("GOLD", "USD"),
         new Instrument("EUR", "USD")
   );

   @Scheduled(fixedRateString = "${pricing.feed.poll-interval-ms:5000}")
   public void poll() {
      log.info("Polling price feed — publishing {} events to SQS...", INSTRUMENTS.size());
      INSTRUMENTS.forEach(instrument -> {
         PriceEvent event = new PriceEvent(
               UUID.randomUUID().toString(),  // messageId für spätere Idempotenz
               instrument.symbol(),
               instrument.currency(),
               randomPrice()
         );
         priceEventPort.publish(event);
      });
   }

   private BigDecimal randomPrice() {
      return BigDecimal
            .valueOf(10 + random.nextDouble() * 1000)
            .setScale(2, RoundingMode.HALF_UP);
   }
}
