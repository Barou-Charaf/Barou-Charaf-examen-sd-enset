package ma.enset.notificationservice;

import org.springframework.context.annotation.*;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
public class KafkaFailurePolicy {
  @Bean
  DefaultErrorHandler kafkaErrorHandler() {
    var handler = new DefaultErrorHandler(new FixedBackOff(2000L, FixedBackOff.UNLIMITED_ATTEMPTS));
    handler.setClassifications(java.util.Map.of(Exception.class, true), true);
    return handler; // Do not commit/drop a record after a database outage.
  }
}
