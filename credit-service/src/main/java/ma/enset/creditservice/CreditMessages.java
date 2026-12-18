package ma.enset.creditservice;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.axonframework.modelling.command.TargetAggregateIdentifier;

public final class CreditMessages {
  private CreditMessages() {}

  public enum Status {
    PENDING,
    ACCEPTED,
    REJECTED
  }

  public record Submit(
      @TargetAggregateIdentifier String reference,
      String ownerId,
      BigDecimal amount,
      int durationMonths,
      Instant submittedAt) {}

  public record Decide(
      @TargetAggregateIdentifier String reference,
      Status status,
      String reason,
      String advisorId,
      Instant decidedAt) {}

  public record Submitted(
      UUID eventId,
      String reference,
      String ownerId,
      BigDecimal amount,
      int durationMonths,
      Instant submittedAt) {}

  public record Decided(
      UUID eventId,
      String reference,
      Status status,
      String reason,
      String advisorId,
      Instant decidedAt) {}
}
