package dev.arthureirich.pricing.pricingservice.adapter.in.sqs;

import dev.arthureirich.pricing.pricingservice.domain.model.PriceEvent;
import dev.arthureirich.pricing.pricingservice.domain.port.out.PriceCachePort;
import io.awspring.cloud.sqs.annotation.SqsListener;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Adapter — empfängt PriceEvents von SQS und schreibt sie in den Cache.
 *
 * At-Least-Once Delivery: SQS kann dieselbe Message mehrfach schicken.
 * TODO: Idempotenz-Check via DynamoDB (messageId) — kommt in nächstem Schritt.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SqsPriceEventConsumer {

   private final PriceCachePort priceCachePort;

   @SqsListener("${pricing.sqs.queue-name}")
   public void consume(PriceEvent event) {
      log.info("Received PriceEvent from SQS: {}_{} = {}",
            event.symbol(), event.currency(), event.value());

      // TODO: Idempotenz-Check hier einbauen
      // if (processedMessageRepository.exists(event.messageId())) return;

      priceCachePort.putPrice(event.toPrice());

      log.debug("Cache updated: {}_{}", event.symbol(), event.currency());
   }
}
