package ma.enset.creditservice;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "credit_outbox", uniqueConstraints = @UniqueConstraint(columnNames = "eventId"))
public class OutboxEvent {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  public Long sequence;

  @Column(nullable = false)
  public UUID eventId;

  @Column(nullable = false)
  public String reference;

  @Column(nullable = false)
  public String topic;

  @Column(nullable = false, columnDefinition = "text")
  public String payload;

  @Column(nullable = false)
  public boolean published;

  protected OutboxEvent() {}

  public OutboxEvent(UUID id, String ref, String topic, String payload) {
    eventId = id;
    reference = ref;
    this.topic = topic;
    this.payload = payload;
  }
}
