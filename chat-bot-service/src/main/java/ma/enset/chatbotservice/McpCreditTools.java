package ma.enset.chatbotservice;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class McpCreditTools implements CreditTools {
  private final McpHttpClient client;
  private final McpJwtSigner signer;
  private final String url;

  public McpCreditTools(
      McpHttpClient client,
      McpJwtSigner signer,
      @Value("${credit.mcp.url:http://localhost:8084/mcp/credit}") String url) {
    this.client = client;
    this.signer = signer;
    this.url = url;
  }

  public String submit(String owner, BigDecimal amount, int duration, String confirmationId) {
    String token =
        signer.issue(
            owner,
            "credit-mcp",
            "credit.submit",
            Map.of(
                "amount",
                amount.toPlainString(),
                "durationMonths",
                duration,
                "confirmationId",
                confirmationId));
    return client
        .tool(url, token, "submit_credit", Map.of("amount", amount, "durationMonths", duration))
        .path("reference")
        .asText();
  }

  public JsonNode track(String owner) {
    return client.tool(
        url, signer.issue(owner, "credit-mcp", "credit.read", Map.of()), "track_credits", Map.of());
  }
}
