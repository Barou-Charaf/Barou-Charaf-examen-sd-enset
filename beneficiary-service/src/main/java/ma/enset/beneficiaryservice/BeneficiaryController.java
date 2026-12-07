package ma.enset.beneficiaryservice;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.net.URI;
import java.util.*;
import java.util.concurrent.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.axonframework.queryhandling.QueryGateway;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
@Tag(name="Bénéficiaires")
@RestController
@RequestMapping("/api/beneficiaries")
public class BeneficiaryController {
    private final CommandGateway commands;
    private final QueryGateway queries;
    public BeneficiaryController(CommandGateway commands, QueryGateway queries) { this.commands=commands;this.queries=queries; }
    public record CreateRequest(@NotBlank @Size(max=100) @Schema(example="Barou") String lastName, @NotBlank @Size(max=100) @Schema(example="Charaf") String firstName,
        @NotBlank @Pattern(regexp="[0-9]{24}") @Schema(example="123456789012345678901234", description="24 chiffres ; 24 zéros simulent un refus") String rib, @NotNull @Schema(example="PHYSICAL") PersonType personType) {}
    public record Created(UUID id) {}
    @Operation(summary="Créer un bénéficiaire")
    @ApiResponse(responseCode="201", description="Création validée ; identifiant retourné")
    @PostMapping
    public CompletableFuture<ResponseEntity<Created>> create(@Valid @RequestBody CreateRequest request) {
        UUID id=UUID.randomUUID();
        return commands.send(new CreateBeneficiaryCommand(id,request.lastName(),request.firstName(),request.rib(),request.personType()))
            .orTimeout(10,TimeUnit.SECONDS).thenApply(result -> ResponseEntity.created(URI.create("/api/beneficiaries/"+id)).body(new Created(id)));
    }
    @Operation(summary="Consulter la liste")
    @GetMapping
    public CompletableFuture<List<BeneficiaryView>> all() {
        return queries.query(new BeneficiaryQueries.All(), ResponseTypes.instanceOf(BeneficiaryList.class)).orTimeout(10,TimeUnit.SECONDS).thenApply(BeneficiaryList::items);
    }
    @Operation(summary="Consulter par identifiant")
    @GetMapping("/{id}")
    public CompletableFuture<ResponseEntity<BeneficiaryView>> get(@PathVariable UUID id) {
        return queries.query(new BeneficiaryQueries.ById(id), ResponseTypes.instanceOf(BeneficiaryView.class))
            .orTimeout(10,TimeUnit.SECONDS).thenApply(v -> v == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(v));
    }
}
