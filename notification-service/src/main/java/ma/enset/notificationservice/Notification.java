package ma.enset.notificationservice;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import ma.enset.common.CreditEvent;

@Entity
@Table(
    name = "credit_notification",
    indexes = @Index(name = "notification_owner_idx", columnList = "ownerId"))
public class Notification {
  @Id public UUID eventId;

  @Column(nullable = false)
  public String ownerId;

  @Column(nullable = false)
  public String reference;

  @Column(nullable = false)
  public String status;

  @Column(nullable = false, length = 1000)
  public String reason;

  @Column(nullable = false)
  public Instant decidedAt;

  @Column(nullable = false)
  public Instant receivedAt;

  public Instant readAt;

  protected Notification() {}

  public Notification(CreditEvent e) {
    eventId = e.eventId();
    ownerId = e.ownerId();
    reference = e.reference();
    status = e.status();
    reason = e.reason();
    decidedAt = e.decidedAt();
    receivedAt = Instant.now();
  }
}
