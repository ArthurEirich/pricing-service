package dev.arthureirich.pricing.pricingservice.adapter.out.sqs;

import dev.arthureirich.pricing.pricingservice.application.exception.DataFeedInterruptedException;
import dev.arthureirich.pricing.pricingservice.domain.model.PriceEvent;
import dev.arthureirich.pricing.pricingservice.domain.port.out.PriceEventPort;
import io.awspring.cloud.sqs.operations.SqsTemplate;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * SQS Producer mit Retry + Exponential Backoff.
 * Nach 4 Versuchen → DataFeedInterruptedException (intern) → 503 (extern generisch).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SqsPriceEventProducer implements PriceEventPort {

   private final SqsTemplate sqsTemplate;

   @Value("${pricing.sqs.queue-name}")
   private String queueName;

   @Override
   @Retry(name = "sqs", fallbackMethod = "publishFallback")
   public void publish(PriceEvent event) {
      log.debug("Publishing PriceEvent to SQS: {}_{}", event.symbol(), event.currency());
      sqsTemplate.send(queueName, event);
      log.info("PriceEvent published: {}_{} = {}", event.symbol(), event.currency(), event.value());
   }

   public void publishFallback(PriceEvent event, Exception e) {
      log.error("SQS unreachable after all retries for {}_{}: {}",
            event.symbol(), event.currency(), e.getMessage());
      throw new DataFeedInterruptedException(
            "SQS unreachable for instrument: " + event.symbol() + "_" + event.currency());
   }
}
