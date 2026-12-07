package ma.enset.beneficiaryservice;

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
@RestController
@RequestMapping("/api/beneficiaries")
public class BeneficiaryController {
    private final CommandGateway commands;
    private final QueryGateway queries;
    public BeneficiaryController(CommandGateway commands, QueryGateway queries) { this.commands=commands;this.queries=queries; }
    public record CreateRequest(@NotBlank @Size(max=100) String lastName, @NotBlank @Size(max=100) String firstName,
        @NotBlank @Pattern(regexp="[0-9]{24}") String rib, @NotNull PersonType personType) {}
    public record Created(UUID id) {}
    @PostMapping
    public CompletableFuture<ResponseEntity<Created>> create(@Valid @RequestBody CreateRequest request) {
        UUID id=UUID.randomUUID();
        return commands.send(new CreateBeneficiaryCommand(id,request.lastName(),request.firstName(),request.rib(),request.personType()))
            .orTimeout(10,TimeUnit.SECONDS).thenApply(result -> ResponseEntity.created(URI.create("/api/beneficiaries/"+id)).body(new Created(id)));
    }
    @GetMapping
    public CompletableFuture<List<BeneficiaryView>> all() {
        return queries.query(new BeneficiaryQueries.All(), ResponseTypes.instanceOf(BeneficiaryList.class)).orTimeout(10,TimeUnit.SECONDS).thenApply(BeneficiaryList::items);
    }
    @GetMapping("/{id}")
    public CompletableFuture<ResponseEntity<BeneficiaryView>> get(@PathVariable UUID id) {
        return queries.query(new BeneficiaryQueries.ById(id), ResponseTypes.instanceOf(BeneficiaryView.class))
            .orTimeout(10,TimeUnit.SECONDS).thenApply(v -> v == null ? ResponseEntity.notFound().build() : ResponseEntity.ok(v));
    }
}
