package dev.arthureirich.pricing.pricingservice.adapter.in.rest;

import dev.arthureirich.pricing.pricingservice.application.service.PriceUnavailableException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class GlobalExceptionHandler {

   @ExceptionHandler(PriceUnavailableException.class)
   public ResponseEntity<Map<String, String>> handlePriceUnavailable(PriceUnavailableException ex) {
      return ResponseEntity
            .status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(Map.of(
                  "error", ex.getMessage(),
                  "message", "Es tut uns leid, aber derzeit können keine Preise für dieses Instrument abgerufen werden."));
   }
}
