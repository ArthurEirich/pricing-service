package dev.arthureirich.pricing.pricingservice.domain.port.out;

import dev.arthureirich.pricing.pricingservice.domain.model.PriceEvent;

/**
 * Output Port — definiert was die Domain vom Messaging-System erwartet.
 * Die konkrete Implementierung (SQS) liegt im Adapter.
 */
public interface PriceEventPort {
   void publish(PriceEvent event);
}
