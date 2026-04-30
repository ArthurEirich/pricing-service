package dev.arthureirich.pricing.pricingservice.adapter.out.sqs;

import dev.arthureirich.pricing.pricingservice.domain.model.PriceEvent;
import dev.arthureirich.pricing.pricingservice.domain.port.out.PriceEventPort;
import io.awspring.cloud.sqs.operations.SqsTemplate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Adapter — implementiert PriceEventPort via AWS SQS.
 * Serialisiert PriceEvent als JSON und schickt es auf die Queue.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SqsPriceEventProducer implements PriceEventPort {

   private final SqsTemplate sqsTemplate;

   @Value("${pricing.sqs.queue-name}")
   private String queueName;

   @Override
   public void publish(PriceEvent event) {
      log.debug("Publishing PriceEvent to SQS: {}_{}", event.symbol(), event.currency());
      sqsTemplate.send(queueName, event);
      log.info("PriceEvent published: {}_{} = {}", event.symbol(), event.currency(), event.value());
   }
}
