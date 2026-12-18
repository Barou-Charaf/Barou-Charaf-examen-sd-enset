package ma.enset.notificationservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.enset.common.CreditEvent;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class DecisionConsumer {
  private final NotificationStore store;
  private final ObjectMapper json;

  public DecisionConsumer(NotificationStore store, ObjectMapper json) {
    this.store = store;
    this.json = json;
  }

  @KafkaListener(topics = "credit.decision.v1", groupId = "credit-notifications-v1")
  public void consume(ConsumerRecord<String, String> record) throws Exception {
    CreditEvent event = json.readValue(record.value(), CreditEvent.class);
    if (!event.reference().equals(record.key()))
      throw new IllegalArgumentException("Event key mismatch");
    store.accept(
        event); // The database transaction commits before the listener returns and Kafka
                // acknowledges.
  }
}
