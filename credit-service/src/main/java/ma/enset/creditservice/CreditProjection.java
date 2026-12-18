package ma.enset.creditservice;

import static ma.enset.creditservice.CreditMessages.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.enset.common.CreditEvent;
import org.axonframework.config.ProcessingGroup;
import org.axonframework.eventhandling.EventHandler;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@ProcessingGroup("credit-projection")
public class CreditProjection {
  private final CreditRepository credits;
  private final OutboxRepository outbox;
  private final ObjectMapper json;

  public CreditProjection(CreditRepository credits, OutboxRepository outbox, ObjectMapper json) {
    this.credits = credits;
    this.outbox = outbox;
    this.json = json;
  }

  @EventHandler
  @Transactional
  public void on(Submitted e) throws Exception {
    if (!credits.existsById(e.reference())) credits.save(new CreditView(e));
    if (outbox.existsByEventId(e.eventId())) return;
    var event =
        new CreditEvent(
            1,
            e.eventId(),
            "CREDIT_CREATED",
            e.reference(),
            e.ownerId(),
            e.amount(),
            e.durationMonths(),
            "PENDING",
            null,
            e.submittedAt(),
            null,
            e.submittedAt());
    outbox.save(
        new OutboxEvent(
            e.eventId(), e.reference(), "credit.created.v1", json.writeValueAsString(event)));
  }

  @EventHandler
  @Transactional
  public void on(Decided e) throws Exception {
    var view = credits.findById(e.reference()).orElseThrow();
    view.decide(e);
    credits.save(view);
    if (outbox.existsByEventId(e.eventId())) return;
    var event =
        new CreditEvent(
            1,
            e.eventId(),
            "CREDIT_DECIDED",
            e.reference(),
            view.ownerId,
            view.amount,
            view.durationMonths,
            e.status().name(),
            e.reason(),
            view.submittedAt,
            e.decidedAt(),
            e.decidedAt());
    outbox.save(
        new OutboxEvent(
            e.eventId(), e.reference(), "credit.decision.v1", json.writeValueAsString(event)));
  }
}
