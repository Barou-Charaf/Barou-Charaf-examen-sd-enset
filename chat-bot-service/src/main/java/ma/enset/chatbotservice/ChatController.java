package ma.enset.chatbotservice;
import java.util.List;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/chat")
public class ChatController {
    private final BankingChatService service;
    public ChatController(BankingChatService service) { this.service=service; }
    public record Request(@NotBlank @Size(max=2000) @Schema(example="Liste les virements et leurs états.") String message) {}
    public record Answer(String answer) {}
    public record Status(boolean openAiConfigured, List<String> tools, boolean readOnly) {}
    @PostMapping @Operation(summary="Poser une question bancaire (lecture seule, sans mémoire)")
    public Answer chat(@Valid @RequestBody Request request) { return new Answer(service.answer(request.message())); }
    @GetMapping("/status") @Operation(summary="Vérifier la clé configurée et les outils MCP disponibles")
    public Status status() { return new Status(service.configured(),service.toolNames(),true); }
    @ExceptionHandler(ChatUnavailableException.class)
    public ResponseEntity<ProblemDetail> unavailable(ChatUnavailableException error) {
        return ResponseEntity.status(503).body(ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,error.getMessage()));
    }
}
