package ma.enset.creditservice;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

/** Stateless MCP JSON-RPC tools over HTTP. Authentication is checked on EACH invocation. */
@RestController
@RequestMapping("/mcp/credit")
public class CreditMcpController {
  private final CreditOperations credits;
  private final ObjectMapper json;

  public CreditMcpController(CreditOperations credits, ObjectMapper json) {
    this.credits = credits;
    this.json = json;
  }

  @PostMapping
  public ResponseEntity<?> rpc(@AuthenticationPrincipal Jwt identity, @RequestBody JsonNode request)
      throws Exception {
    Object id = request.has("id") ? json.convertValue(request.get("id"), Object.class) : null;
    String method = request.path("method").asText();
    if (!"2.0".equals(request.path("jsonrpc").asText()))
      return error(id, -32600, "Invalid JSON-RPC version");
    if (method.equals("notifications/initialized")) return ResponseEntity.accepted().build();
    if (id == null) return ResponseEntity.accepted().build();
    Object result;
    switch (method) {
      case "initialize":
        result =
            Map.of(
                "protocolVersion",
                "2025-03-26",
                "capabilities",
                Map.of("tools", Map.of()),
                "serverInfo",
                Map.of("name", "credit-service", "version", "1.0.0"));
        break;
      case "tools/list":
        result =
            Map.of(
                "tools",
                List.of(
                    Map.of(
                        "name",
                        "submit_credit",
                        "description",
                        "Submit the exact credit explicitly confirmed in Telegram. Identity and"
                            + " confirmation are verified by the server.",
                        "inputSchema",
                        Map.of(
                            "type",
                            "object",
                            "properties",
                            Map.of(
                                "amount",
                                Map.of("type", "number"),
                                "durationMonths",
                                Map.of("type", "integer")),
                            "required",
                            List.of("amount", "durationMonths"),
                            "additionalProperties",
                            false)),
                    Map.of(
                        "name",
                        "track_credits",
                        "description",
                        "List credit requests belonging to the verified linked client only.",
                        "inputSchema",
                        Map.of(
                            "type",
                            "object",
                            "properties",
                            Map.of(),
                            "additionalProperties",
                            false))));
        break;
      case "tools/call":
        var params = request.path("params");
        var args = params.path("arguments");
        var name = params.path("name").asText();
        try {
          Object value;
          if (name.equals("submit_credit")) {
            if (!"credit.submit".equals(identity.getClaimAsString("scope")))
              return ResponseEntity.status(403).build();
            if (!args.isObject()
                || args.size() != 2
                || !args.path("amount").isNumber()
                || (!args.path("durationMonths").isIntegralNumber()
                    || !args.path("durationMonths").canConvertToInt()))
              return error(id, -32602, "Only amount and durationMonths are accepted");
            var amount = args.get("amount").decimalValue();
            int duration = args.get("durationMonths").intValue();
            // Amount, duration and idempotency key are bound to the explicit confirmation.
            if (amount.compareTo(new java.math.BigDecimal(identity.getClaimAsString("amount"))) != 0
                || duration != ((Number) identity.getClaim("durationMonths")).intValue())
              return ResponseEntity.status(403).build();
            value =
                Map.of(
                    "reference",
                    credits.submit(
                        identity.getSubject(),
                        amount,
                        duration,
                        identity.getClaimAsString("confirmationId")),
                    "status",
                    "PENDING");
          } else if (name.equals("track_credits")) {
            if (!"credit.read".equals(identity.getClaimAsString("scope")))
              return ResponseEntity.status(403).build();
            if (!args.isObject() || args.size() != 0)
              return error(id, -32602, "No identity argument is accepted");
            value = credits.mine(identity.getSubject());
          } else return error(id, -32601, "Unknown tool");
          result =
              Map.of(
                  "content",
                  List.of(Map.of("type", "text", "text", json.writeValueAsString(value))),
                  "isError",
                  false);
        } catch (Exception e) {
          result =
              Map.of(
                  "content",
                  List.of(
                      Map.of(
                          "type",
                          "text",
                          "text",
                          "Credit operation failed; no automatic resubmission")),
                  "isError",
                  true);
        }
        break;
      case "ping":
        result = Map.of();
        break;
      default:
        return error(id, -32601, "Unknown method");
    }
    return ResponseEntity.ok(Map.of("jsonrpc", "2.0", "id", id, "result", result));
  }

  private ResponseEntity<?> error(Object id, int code, String message) {
    var body = new LinkedHashMap<String, Object>();
    body.put("jsonrpc", "2.0");
    body.put("id", id);
    body.put("error", Map.of("code", code, "message", message));
    return ResponseEntity.ok(body);
  }
}
