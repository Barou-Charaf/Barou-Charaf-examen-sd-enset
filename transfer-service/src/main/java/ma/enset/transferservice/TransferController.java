package ma.enset.transferservice;

import java.util.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.net.URI;
import java.util.concurrent.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
@RestController @RequestMapping("/api/transfers")
public class TransferController {
    private final CommandGateway commands;
    private final QueryGateway queries;
    public TransferController(CommandGateway commands, QueryGateway queries) { this.commands=commands;this.queries=queries; }
    public record CreateRequest(@NotNull UUID beneficiaryId, @NotNull @Pattern(regexp="[0-9]{24}") String sourceRib,
        @NotNull @DecimalMin(value="100",inclusive=false) @Digits(integer=17,fraction=2) BigDecimal amount,
        @NotBlank @Size(max=500) String description, @NotNull TransferType type) {}
    public record StatusRequest(@NotNull TransferStatus status) {}
    public record Created(UUID id) {}
    @PostMapping public CompletableFuture<ResponseEntity<Created>> create(@Valid @RequestBody CreateRequest r) {
        UUID id=UUID.randomUUID();
        return commands.send(new CreateTransferCommand(id,r.beneficiaryId(),r.sourceRib(),r.amount(),r.description(),Instant.now(),r.type()))
            .orTimeout(15,TimeUnit.SECONDS).thenApply(v -> ResponseEntity.created(URI.create("/api/transfers/"+id)).body(new Created(id)));
    }
    @PatchMapping("/{id}/status") public CompletableFuture<ResponseEntity<Void>> change(@PathVariable UUID id, @Valid @RequestBody StatusRequest r) {
        return commands.send(new ChangeTransferStatusCommand(id,r.status())).orTimeout(10,TimeUnit.SECONDS)
            .thenApply(v -> ResponseEntity.noContent().build());
    }
    @GetMapping public CompletableFuture<List<TransferView>> all() {
        return queries.query(new TransferQueries.All(),TransferQueries.Result.class).orTimeout(10,TimeUnit.SECONDS).thenApply(TransferQueries.Result::items);
    }
    @GetMapping("/{id}") public CompletableFuture<ResponseEntity<TransferView>> get(@PathVariable UUID id) {
        return queries.query(new TransferQueries.ById(id),TransferView.class).orTimeout(10,TimeUnit.SECONDS)
            .thenApply(v -> v==null ? ResponseEntity.notFound().build() : ResponseEntity.ok(v));
    }
}
