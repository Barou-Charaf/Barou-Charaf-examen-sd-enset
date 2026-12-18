package ma.enset.notificationservice;

import ma.enset.common.CreditEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationStore {
  private final NotificationRepository repository;

  public NotificationStore(NotificationRepository repository) {
    this.repository = repository;
  }

  @Transactional
  public void accept(CreditEvent e) {
    if (e.schemaVersion() != 1
        || !"CREDIT_DECIDED".equals(e.type())
        || e.eventId() == null
        || e.ownerId() == null
        || e.ownerId().isBlank()
        || e.reference() == null
        || e.reason() == null
        || e.reason().isBlank()
        || e.decidedAt() == null
        || !("ACCEPTED".equals(e.status()) || "REJECTED".equals(e.status())))
      throw new IllegalArgumentException("Invalid credit decision event");
    if (repository.existsById(e.eventId())) return;
    repository.saveAndFlush(new Notification(e));
  }
}
