package dev.arthureirich.pricing.pricingservice.adapter.out.cache;

import dev.arthureirich.pricing.pricingservice.domain.model.Instrument;
import dev.arthureirich.pricing.pricingservice.domain.model.Price;
import dev.arthureirich.pricing.pricingservice.domain.port.out.PriceCachePort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * Redis Cache Adapter — ersetzt CaffeinePriceCacheAdapter.
 *
 * Warum Redis statt Caffeine?
 * - Distributed: alle Service-Instanzen teilen denselben Cache-State
 * - Bei Caffeine: jede Instanz hat eigenen In-Memory Cache — nach Deployment
 *   ist der Cache kalt, alle Instanzen müssen erst "aufwärmen"
 * - Bei Redis: eine Instanz schreibt, alle anderen lesen sofort den aktuellen Wert
 *
 * In Produktion (AWS): Caffeine → ElastiCache (= AWS Managed Redis)
 * Interface PriceCachePort bleibt identisch — Hexagonale Architektur zahlt sich aus.
 *
 * Key-Format: "price:SYMBOL_CURRENCY" z.B. "price:BTC_USD"
 * TTL: konfigurierbar via cache.redis.ttl-seconds (default 60s)
 */
@Slf4j
@Component
@Primary
@RequiredArgsConstructor
public class RedisPriceCacheAdapter implements PriceCachePort {

   private static final String KEY_PREFIX = "price:";

   private final RedisTemplate<String, Price> priceRedisTemplate;

   @Value("${cache.redis.ttl-seconds:60}")
   private long ttlSeconds;

   @Override
   public Optional<Price> getPrice(Instrument instrument) {
      String key = cacheKey(instrument);
      Price price = priceRedisTemplate.opsForValue().get(key);
      log.debug("Cache {} for key: {}", price != null ? "HIT" : "MISS", key);
      return Optional.ofNullable(price);
   }

   @Override
   public void putPrice(Price price) {
      String key = cacheKey(new Instrument(price.symbol(), price.currency()));
      priceRedisTemplate.opsForValue().set(key, price, Duration.ofSeconds(ttlSeconds));
      log.debug("Cached price: {} = {} (TTL: {}s)", key, price.value(), ttlSeconds);
   }

   private String cacheKey(Instrument instrument) {
      return KEY_PREFIX + instrument.symbol() + "_" + instrument.currency();
   }
}
