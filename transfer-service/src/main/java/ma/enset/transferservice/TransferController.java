package ma.enset.transferservice;

import java.util.*;
import java.math.BigDecimal;
import java.time.Instant;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.net.URI;
import java.util.concurrent.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
@Tag(name="Virements")
@RestController @RequestMapping("/api/transfers")
public class TransferController {
    private final CommandGateway commands;
    private final QueryGateway queries;
    public TransferController(CommandGateway commands, QueryGateway queries) { this.commands=commands;this.queries=queries; }
    public record CreateRequest(@NotNull @Schema(description="Copier l’identifiant d’un bénéficiaire existant depuis son Swagger", example="00000000-0000-0000-0000-000000000001") UUID beneficiaryId, @NotNull @Pattern(regexp="[0-9]{24}") @Schema(example="123456789012345678901234") String sourceRib,
        @NotNull @DecimalMin(value="100",inclusive=false) @Digits(integer=17,fraction=2) @Schema(example="150.00", description="Strictement supérieur à 100 DH ; solde simulé 10 000 DH") BigDecimal amount,
        @NotBlank @Size(max=500) @Schema(example="Virement de démonstration") String description, @NotNull @Schema(example="NORMAL") TransferType type) {}
    public record StatusRequest(@NotNull @Schema(example="EXECUTED") TransferStatus status) {}
    public record Created(UUID id) {}
    @Operation(summary="Créer un virement")
    @ApiResponse(responseCode="201", description="Création validée ; identifiant retourné")
    @PostMapping public CompletableFuture<ResponseEntity<Created>> create(@Valid @RequestBody CreateRequest r) {
        UUID id=UUID.randomUUID();
        return commands.send(new CreateTransferCommand(id,r.beneficiaryId(),r.sourceRib(),r.amount(),r.description(),Instant.now(),r.type()))
            .orTimeout(15,TimeUnit.SECONDS).thenApply(v -> ResponseEntity.created(URI.create("/api/transfers/"+id)).body(new Created(id)));
    }
    @Operation(summary="Changer l’état d’un virement", description="PENDING vers EXECUTED, REJECTED ou CANCELED uniquement. Un état terminal ne peut plus changer.")
    @ApiResponse(responseCode="204", description="Changement validé ; aucun corps de réponse")
    @PatchMapping("/{id}/status") public CompletableFuture<ResponseEntity<Void>> change(@PathVariable UUID id, @Valid @RequestBody StatusRequest r) {
        return commands.send(new ChangeTransferStatusCommand(id,r.status())).orTimeout(10,TimeUnit.SECONDS)
            .thenApply(v -> ResponseEntity.noContent().build());
    }
    @Operation(summary="Consulter la liste")
    @GetMapping public CompletableFuture<List<TransferView>> all() {
        return queries.query(new TransferQueries.All(),TransferQueries.Result.class).orTimeout(10,TimeUnit.SECONDS).thenApply(TransferQueries.Result::items);
    }
    @Operation(summary="Consulter par identifiant")
    @GetMapping("/{id}") public CompletableFuture<ResponseEntity<TransferView>> get(@PathVariable UUID id) {
        return queries.query(new TransferQueries.ById(id),TransferView.class).orTimeout(10,TimeUnit.SECONDS)
            .thenApply(v -> v==null ? ResponseEntity.notFound().build() : ResponseEntity.ok(v));
    }
}
