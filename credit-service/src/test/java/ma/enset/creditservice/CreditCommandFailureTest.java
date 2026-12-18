package ma.enset.creditservice;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.*;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class CreditCommandFailureTest {
  @Test
  void commandTimeoutNeverLooksLikeSuccessfulPersistence() throws Exception {
    var gateway = mock(CommandGateway.class);
    var repository = mock(CreditRepository.class);
    @SuppressWarnings("unchecked")
    CompletableFuture<Object> pending = mock(CompletableFuture.class);
    when(gateway.send(any())).thenReturn(pending);
    when(pending.get(15, TimeUnit.SECONDS)).thenThrow(new TimeoutException());
    var service = new CreditOperations(gateway, repository);
    assertThatThrownBy(
            () ->
                service.submit("owner", new BigDecimal("12000"), 24, UUID.randomUUID().toString()))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("503");
    when(repository.existsById("CR-test")).thenReturn(true);
    assertThatThrownBy(
            () -> service.decide("CR-test", CreditMessages.Status.ACCEPTED, "Validé", "advisor"))
        .isInstanceOf(ResponseStatusException.class)
        .hasMessageContaining("503");
  }
}
