package ma.enset.creditservice;

import static ma.enset.creditservice.CreditMessages.*;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    name = "credit_view",
    indexes = {
      @Index(name = "credit_owner_idx", columnList = "ownerId"),
      @Index(name = "credit_date_idx", columnList = "submittedAt")
    })
public class CreditView {
  @Id public String reference;

  @Column(nullable = false)
  public String ownerId;

  @Column(nullable = false, precision = 19, scale = 2)
  public BigDecimal amount;

  @Column(nullable = false)
  public int durationMonths;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false)
  public Status status;

  @Column(nullable = false)
  public Instant submittedAt;

  public Instant decidedAt;

  @Column(length = 1000)
  public String reason;

  public String advisorId;

  protected CreditView() {}

  public CreditView(Submitted e) {
    reference = e.reference();
    ownerId = e.ownerId();
    amount = e.amount();
    durationMonths = e.durationMonths();
    submittedAt = e.submittedAt();
    status = Status.PENDING;
  }

  public void decide(Decided e) {
    status = e.status();
    reason = e.reason();
    decidedAt = e.decidedAt();
    advisorId = e.advisorId();
  }
}
