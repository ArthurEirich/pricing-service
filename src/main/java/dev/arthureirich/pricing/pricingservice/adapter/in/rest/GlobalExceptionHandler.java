package dev.arthureirich.pricing.pricingservice.adapter.in.rest;

import dev.arthureirich.pricing.pricingservice.application.exception.DataFeedInterruptedException;
import dev.arthureirich.pricing.pricingservice.application.exception.PriceUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * Globaler Exception Handler.
 *
 * Security-Prinzip: Fail informatively internally, fail generically externally.
 * Beide Exceptions werden auf dieselbe generische 503-Response gemappt —
 * kein Hinweis nach außen ob der Cache leer ist oder der Feed unterbrochen wurde.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

   private static final Map<String, String> PRICE_UNAVAILABLE_RESPONSE = Map.of(
         "error", "Price temporarily unavailable",
         "message", "Please retry shortly"
   );

   @ExceptionHandler(PriceUnavailableException.class)
   public ResponseEntity<Map<String, String>> handlePriceUnavailable(PriceUnavailableException ex) {
      log.warn("Price unavailable: {}", ex.getMessage());
      return ResponseEntity
            .status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(PRICE_UNAVAILABLE_RESPONSE);
   }

   @ExceptionHandler(DataFeedInterruptedException.class)
   public ResponseEntity<Map<String, String>> handleDataFeedInterrupted(DataFeedInterruptedException ex) {
      // Intern mit vollem Detail loggen — extern generische Message
      log.error("Data feed interrupted: {}", ex.getMessage());
      return ResponseEntity
            .status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(PRICE_UNAVAILABLE_RESPONSE);
   }
}
