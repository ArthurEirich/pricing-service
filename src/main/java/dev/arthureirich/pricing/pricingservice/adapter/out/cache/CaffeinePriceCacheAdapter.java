package dev.arthureirich.pricing.pricingservice.adapter.out.cache;

import dev.arthureirich.pricing.pricingservice.domain.model.Instrument;
import dev.arthureirich.pricing.pricingservice.domain.model.Price;
import dev.arthureirich.pricing.pricingservice.domain.port.out.PriceCachePort;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
@RequiredArgsConstructor
public class CaffeinePriceCacheAdapter implements PriceCachePort {

   private static final String CACHE_NAME = "prices";
   private final CacheManager cacheManager;

   @Override
   public Optional<Price> getPrice(Instrument instrument) {
      Cache cache = cacheManager.getCache(CACHE_NAME);
      if (cache == null) {
         return Optional.empty();
      }
      Cache.ValueWrapper wrapper = cache.get(cacheKey(instrument));
      return Optional.ofNullable(wrapper).map(valueWrapper -> (Price) valueWrapper.get());
   }

   @Override
   public void putPrice(Price price) {
      Cache cache = cacheManager.getCache(CACHE_NAME);
      if (cache != null) {
         cache.put(
               cacheKey(new Instrument(price.symbol(), price.currency())),
               price
         );
      }
   }

   private String cacheKey(Instrument instrument) {
      return instrument.symbol() + "_" + instrument.currency();
   }
}
