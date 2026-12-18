package ma.enset.creditservice;

import static ma.enset.creditservice.CreditMessages.*;
import static org.assertj.core.api.Assertions.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.axonframework.test.aggregate.AggregateTestFixture;
import org.junit.jupiter.api.*;

class CreditAggregateTest {
  AggregateTestFixture<CreditAggregate> fixture;
  Instant now = Instant.now();
  String ref = "CR-demo";
  Submitted submitted;

  @BeforeEach
  void init() {
    fixture = new AggregateTestFixture<>(CreditAggregate.class);
    fixture.registerIgnoredField(Submitted.class, "eventId");
    submitted = new Submitted(UUID.randomUUID(), ref, "owner", new BigDecimal("12000.00"), 24, now);
  }

  @Test
  void recordsSubmissionWithUniqueEventIdentifier() {
    fixture
        .givenNoPriorActivity()
        .when(new Submit(ref, "owner", new BigDecimal("12000.00"), 24, now))
        .expectSuccessfulHandlerExecution()
        .expectEvents(submitted);
  }

  @Test
  void repeatedSubmissionIsIdempotent() {
    fixture
        .given(submitted)
        .when(new Submit(ref, "owner", new BigDecimal("12000"), 24, now.plusSeconds(1)))
        .expectSuccessfulHandlerExecution()
        .expectNoEvents();
  }

  @Test
  void reusedConfirmationCannotChangeAmount() {
    fixture
        .given(submitted)
        .when(new Submit(ref, "owner", new BigDecimal("20000"), 24, now))
        .expectException(CreditException.class)
        .expectNoEvents();
  }

  @Test
  void blankReasonRejected() {
    fixture
        .given(submitted)
        .when(new Decide(ref, Status.REJECTED, "  ", "advisor", now.plusSeconds(20)))
        .expectException(CreditException.class)
        .expectNoEvents();
  }

  @Test
  void decisionCannotReturnToPending() {
    fixture
        .given(submitted)
        .when(new Decide(ref, Status.PENDING, "Invalid", "advisor", now.plusSeconds(20)))
        .expectException(CreditException.class)
        .expectNoEvents();
  }

  @Test
  void acceptedAndRejectedAreFinal() {
    for (Status status : new Status[] {Status.ACCEPTED, Status.REJECTED}) {
      init();
      fixture
          .given(
              submitted,
              new Decided(UUID.randomUUID(), ref, status, "Motif", "advisor", now.plusSeconds(30)))
          .when(
              new Decide(
                  ref,
                  status == Status.ACCEPTED ? Status.REJECTED : Status.ACCEPTED,
                  "Autre motif",
                  "advisor",
                  now.plusSeconds(40)))
          .expectException(CreditException.class)
          .expectNoEvents();
    }
  }
}
