package ma.enset.creditservice;

import java.util.concurrent.TimeUnit;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OutboxPublisher {
  private final OutboxRepository repository;
  private final KafkaTemplate<String, String> kafka;

  public OutboxPublisher(OutboxRepository repository, KafkaTemplate<String, String> kafka) {
    this.repository = repository;
    this.kafka = kafka;
  }

  @Transactional
  public void publish() throws Exception {
    for (var row : repository.findTop50ByPublishedFalseOrderBySequenceAsc()) {
      kafka.send(row.topic, row.reference, row.payload).get(10, TimeUnit.SECONDS);
      row.published = true;
      repository.save(row);
    }
  }
}
