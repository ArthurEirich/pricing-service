package dev.arthureirich.pricing.pricingservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.enhanced.dynamodb.DynamoDbEnhancedClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

import java.net.URI;

/**
 * DynamoDB Client Konfiguration.
 * endpoint-override ermöglicht lokale Entwicklung mit LocalStack.
 * In Produktion (echtes AWS) einfach endpoint-override weglassen.
 */
@Configuration
public class DynamoDbConfig {

   @Value("${spring.cloud.aws.region.static}")
   private String region;

   @Value("${spring.cloud.aws.credentials.access-key}")
   private String accessKey;

   @Value("${spring.cloud.aws.credentials.secret-key}")
   private String secretKey;

   @Value("${pricing.dynamodb.endpoint:#{null}}")
   private String endpointOverride;

   @Bean
   public DynamoDbClient dynamoDbClient() {
      var builder = DynamoDbClient
            .builder()
            .region(Region.of(region))
            .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)));

      if (endpointOverride != null) {
         builder.endpointOverride(URI.create(endpointOverride));
      }

      return builder.build();
   }

   @Bean
   public DynamoDbEnhancedClient dynamoDbEnhancedClient(DynamoDbClient dynamoDbClient) {
      return DynamoDbEnhancedClient
            .builder()
            .dynamoDbClient(dynamoDbClient)
            .build();
   }
}
