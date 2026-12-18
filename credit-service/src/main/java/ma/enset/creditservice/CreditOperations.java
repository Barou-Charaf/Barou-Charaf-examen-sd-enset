package ma.enset.creditservice;

import static ma.enset.creditservice.CreditMessages.*;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CreditOperations {
  private final CommandGateway commands;
  private final CreditRepository credits;

  public CreditOperations(CommandGateway commands, CreditRepository credits) {
    this.commands = commands;
    this.credits = credits;
  }

  public String submit(String owner, BigDecimal amount, int duration, String requestId) {
    UUID.fromString(requestId);
    String reference =
        "CR-" + UUID.nameUUIDFromBytes((owner + ":" + requestId).getBytes(StandardCharsets.UTF_8));
    dispatch(new Submit(reference, owner, amount, duration, Instant.now()));
    return reference;
  }

  public List<CreditView> mine(String owner) {
    return credits.findAllByOwnerIdOrderBySubmittedAtDesc(owner);
  }

  public CreditView mine(String owner, String reference) {
    return credits
        .findByReferenceAndOwnerId(reference, owner)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
  }

  public void decide(String reference, Status status, String reason, String advisor) {
    if (!credits.existsById(reference)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    dispatch(new Decide(reference, status, reason, advisor, Instant.now()));
  }

  private void dispatch(Object command) {
    try {
      // CompletableFuture distinguishes an acknowledged void decision from a timeout.
      commands.send(command).get(15, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "CREDIT_RESULT_UNCERTAIN");
    } catch (TimeoutException e) {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "CREDIT_RESULT_UNCERTAIN");
    } catch (ExecutionException e) {
      if (e.getCause() instanceof RuntimeException failure) throw failure;
      throw new ResponseStatusException(
          HttpStatus.SERVICE_UNAVAILABLE, "CREDIT_COMMAND_UNAVAILABLE");
    }
  }

  public Dashboard dashboard(LocalDate from, LocalDate to, Status status) {
    if (from != null && to != null && from.isAfter(to))
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid period");
    Instant start =
        from == null
            ? Instant.parse("1970-01-01T00:00:00Z")
            : from.atStartOfDay(ZoneOffset.UTC).toInstant();
    Instant end =
        to == null
            ? Instant.parse("9999-12-31T00:00:00Z")
            : to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
    var all =
        credits.findBySubmittedAtGreaterThanEqualAndSubmittedAtLessThanOrderBySubmittedAtDesc(
            start, end);
    long pending = all.stream().filter(c -> c.status == Status.PENDING).count();
    long accepted = all.stream().filter(c -> c.status == Status.ACCEPTED).count();
    var average =
        all.stream()
            .filter(c -> c.decidedAt != null)
            .mapToLong(c -> Duration.between(c.submittedAt, c.decidedAt).toSeconds())
            .average();
    return new Dashboard(
        all.size(),
        pending,
        accepted,
        all.size() - pending - accepted,
        average.isPresent() ? average.getAsDouble() : null,
        all.stream().filter(c -> status == null || c.status == status).toList());
  }

  public record Dashboard(
      long total,
      long pending,
      long accepted,
      long rejected,
      Double averageDecisionSeconds,
      List<CreditView> requests) {}
}
