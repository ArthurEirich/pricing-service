package dev.arthureirich.pricing.pricingservice.adapter.in.sqs;

import dev.arthureirich.pricing.pricingservice.adapter.out.dynamodb.DynamoDbPricingAdapter;
import dev.arthureirich.pricing.pricingservice.domain.model.PriceEvent;
import dev.arthureirich.pricing.pricingservice.domain.port.out.PriceCachePort;
import io.awspring.cloud.sqs.annotation.SqsListener;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * SQS Consumer — empfängt PriceEvents und verarbeitet sie.
 *
 * Idempotenz-Flow:
 * 1. messageId in DynamoDB prüfen — bereits verarbeitet? → ignorieren
 * 2. Preis in Caffeine Cache schreiben
 * 3. Preis in DynamoDB persistieren
 * 4. messageId als verarbeitet markieren
 *
 * Bei Exception → SQS retried (maxReceiveCount=2) → dann DLQ
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SqsPriceEventConsumer {

   private final PriceCachePort priceCachePort;
   private final DynamoDbPricingAdapter dynamoDbPricingAdapter;

   @SqsListener("${pricing.sqs.queue-name}")
   public void consume(PriceEvent event) {
      log.info("Received PriceEvent from SQS: {}_{} = {}",
            event.symbol(), event.currency(), event.value());

      // Idempotenz-Check — doppelte Message? Ignorieren.
      if (dynamoDbPricingAdapter.isAlreadyProcessed(event.messageId())) {
         log.warn("Duplicate message ignored: {}", event.messageId());
         return;
      }

      // Cache aktualisieren
      priceCachePort.putPrice(event.toPrice());

      // In DynamoDB persistieren
      dynamoDbPricingAdapter.savePricingResult(event);

      // Als verarbeitet markieren
      dynamoDbPricingAdapter.markAsProcessed(event.messageId());

      log.debug("PriceEvent fully processed: {}", event.messageId());
   }
}
