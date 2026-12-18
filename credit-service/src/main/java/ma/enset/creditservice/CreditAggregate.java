package ma.enset.creditservice;

import static ma.enset.creditservice.CreditMessages.*;
import static org.axonframework.modelling.command.AggregateLifecycle.apply;

import java.math.BigDecimal;
import java.util.UUID;
import org.axonframework.commandhandling.CommandHandler;
import org.axonframework.eventsourcing.EventSourcingHandler;
import org.axonframework.modelling.command.*;
import org.axonframework.spring.stereotype.Aggregate;

@Aggregate
public class CreditAggregate {
  @AggregateIdentifier private String reference;
  private String ownerId, reason;
  private BigDecimal amount;
  private int durationMonths;
  private Status status;

  public CreditAggregate() {}

  @CommandHandler
  @CreationPolicy(AggregateCreationPolicy.CREATE_IF_MISSING)
  public String submit(Submit c) {
    if (c.ownerId() == null
        || c.ownerId().isBlank()
        || c.amount() == null
        || c.amount().signum() <= 0
        || c.amount().scale() > 2
        || c.amount().precision() - c.amount().scale() > 15
        || c.durationMonths() < 1
        || c.durationMonths() > 360
        || c.submittedAt() == null) throw new CreditException("INVALID_CREDIT");
    if (reference != null) {
      if (!ownerId.equals(c.ownerId())
          || amount.compareTo(c.amount()) != 0
          || durationMonths != c.durationMonths())
        throw new CreditException("IDEMPOTENCY_CONFLICT");
      return reference;
    }
    apply(
        new Submitted(
            UUID.randomUUID(),
            c.reference(),
            c.ownerId(),
            c.amount(),
            c.durationMonths(),
            c.submittedAt()));
    return c.reference();
  }

  @CommandHandler
  public void decide(Decide c) {
    if (c.status() == null
        || c.status() == Status.PENDING
        || c.reason() == null
        || c.reason().isBlank()
        || c.reason().length() > 1000
        || c.advisorId() == null
        || c.advisorId().isBlank()
        || c.decidedAt() == null) throw new CreditException("INVALID_DECISION");
    if (status != Status.PENDING) {
      if (status == c.status() && reason.equals(c.reason().trim())) return;
      throw new CreditException("ALREADY_DECIDED");
    }
    apply(
        new Decided(
            UUID.randomUUID(),
            reference,
            c.status(),
            c.reason().trim(),
            c.advisorId(),
            c.decidedAt()));
  }

  @EventSourcingHandler
  public void on(Submitted e) {
    reference = e.reference();
    ownerId = e.ownerId();
    amount = e.amount();
    durationMonths = e.durationMonths();
    status = Status.PENDING;
  }

  @EventSourcingHandler
  public void on(Decided e) {
    status = e.status();
    reason = e.reason();
  }
}
