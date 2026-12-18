package ma.enset.creditservice;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.*;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopics {
  @Bean
  NewTopic createdTopic() {
    return TopicBuilder.name("credit.created.v1").partitions(3).replicas(1).build();
  }

  @Bean
  NewTopic decisionTopic() {
    return TopicBuilder.name("credit.decision.v1").partitions(3).replicas(1).build();
  }
}
