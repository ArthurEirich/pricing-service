package dev.arthureirich.pricing.pricingservice.config;

import dev.arthureirich.pricing.pricingservice.domain.model.Price;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Redis Konfiguration.
 *
 * Bewusste Entscheidung: RedisTemplate<String, Price> statt @Cacheable-Abstraction.
 * Warum: explizite TTL-Kontrolle pro putPrice()-Call — bei @Cacheable muss TTL
 * global konfiguriert werden. Im Finanzkontext wollen wir TTL pro Instrument
 * potenziell unterschiedlich setzen können (zukünftige Anforderung).
 *
 * Serialisierung: Jackson JSON — human-readable in Redis, debuggbar via redis-cli.
 * Price ist ein Java Record — Jackson 2.12+ unterstützt Records nativ.
 */
@Configuration
public class RedisConfig {

   @Bean
   public RedisTemplate<String, Price> priceRedisTemplate(RedisConnectionFactory connectionFactory) {
      RedisTemplate<String, Price> template = new RedisTemplate<>();
      template.setConnectionFactory(connectionFactory);

      // Keys als plain String — lesbar in redis-cli: "price:BTC_USD"
      StringRedisSerializer stringSerializer = new StringRedisSerializer();
      template.setKeySerializer(stringSerializer);
      template.setHashKeySerializer(stringSerializer);

      // Values als JSON — Jackson serialisiert Price Record direkt
      ObjectMapper mapper = JsonMapper.builder().build();
      JacksonJsonRedisSerializer<Price> valueSerializer = new JacksonJsonRedisSerializer<>(mapper, Price.class);
      template.setValueSerializer(valueSerializer);
      template.setHashValueSerializer(valueSerializer);

      template.afterPropertiesSet();
      return template;
   }
}
