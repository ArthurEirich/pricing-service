package dev.arthureirich.pricing.pricingservice.application.exception;

/**
 * Wird geworfen wenn der Preisfeed unterbrochen ist und keine aktuellen Preise
 * geliefert werden können.
 *
 * WICHTIG: Diese Exception wird intern geloggt aber NICHT nach außen exponiert.
 * Der GlobalExceptionHandler mappt sie auf dieselbe generische 503-Response
 * wie PriceUnavailableException — um Information Disclosure zu vermeiden.
 */
public class DataFeedInterruptedException extends RuntimeException {

   public DataFeedInterruptedException(String reason) {
      super("Data feed interrupted: " + reason);
   }
}
