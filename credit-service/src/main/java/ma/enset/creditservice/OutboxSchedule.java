package ma.enset.creditservice;

import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "outbox.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxSchedule {
  private final OutboxPublisher publisher;

  public OutboxSchedule(OutboxPublisher publisher) {
    this.publisher = publisher;
  }

  @Scheduled(fixedDelayString = "${outbox.delay-ms:2000}")
  public void tick() {
    try {
      publisher.publish();
    } catch (Exception e) {
      LoggerFactory.getLogger(getClass())
          .warn(
              "Kafka publication pending; outbox retained for retry ({})",
              e.getClass().getSimpleName());
    }
  }
}
