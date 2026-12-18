package ma.enset.chatbotservice;

import com.fasterxml.jackson.databind.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.stereotype.Component;

@Component
public class McpHttpClient {
  private final ObjectMapper json;
  private final HttpClient http =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

  public McpHttpClient(ObjectMapper json) {
    this.json = json;
  }

  public JsonNode exchange(String url, String token, String method, Map<String, Object> params) {
    String session = null;
    try {
      var init =
          post(
              url,
              token,
              null,
              Map.of(
                  "jsonrpc",
                  "2.0",
                  "id",
                  1,
                  "method",
                  "initialize",
                  "params",
                  Map.of(
                      "protocolVersion",
                      "2025-03-26",
                      "capabilities",
                      Map.of(),
                      "clientInfo",
                      Map.of("name", "ebank-chatbot", "version", "1.0"))));
      session = init.headers().firstValue("Mcp-Session-Id").orElse(null);
      post(url, token, session, Map.of("jsonrpc", "2.0", "method", "notifications/initialized"));
      var response =
          post(
              url,
              token,
              session,
              Map.of("jsonrpc", "2.0", "id", 2, "method", method, "params", params));
      String body = response.body();
      JsonNode node;
      if (response
          .headers()
          .firstValue("content-type")
          .orElse("")
          .startsWith("text/event-stream")) {
        node = null;
        for (String line : body.split("\n"))
          if (line.startsWith("data:")) {
            var part = json.readTree(line.substring(5).trim());
            if (part.path("id").asInt() == 2) {
              node = part;
              break;
            }
          }
        if (node == null) throw new IllegalStateException("Missing MCP response");
      } else node = json.readTree(body);
      if (node.has("error")) throw new IllegalStateException("MCP protocol error");
      return node.path("result");
    } catch (Exception e) {
      throw new IllegalStateException("MCP service unavailable");
    } finally {
      if (session != null)
        try {
          http.send(
              request(url, token, session).DELETE().build(),
              HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) {
        }
    }
  }

  public JsonNode tool(String url, String token, String name, Map<String, Object> args) {
    var result = exchange(url, token, "tools/call", Map.of("name", name, "arguments", args));
    if (result.path("isError").asBoolean()) throw new IllegalStateException("MCP tool failed");
    try {
      return json.readTree(result.path("content").get(0).path("text").asText());
    } catch (Exception e) {
      throw new IllegalStateException("Invalid MCP response");
    }
  }

  private HttpRequest.Builder request(String url, String token, String session) {
    var r =
        HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(25))
            .header("Authorization", "Bearer " + token)
            .header("Accept", "application/json, text/event-stream")
            .header("MCP-Protocol-Version", "2025-03-26");
    if (session != null) r.header("Mcp-Session-Id", session);
    return r;
  }

  private HttpResponse<String> post(
      String url, String token, String session, Map<String, Object> body) throws Exception {
    var r =
        http.send(
            request(url, token, session)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                .build(),
            HttpResponse.BodyHandlers.ofString());
    if (r.statusCode() < 200 || r.statusCode() >= 300)
      throw new IllegalStateException("MCP authentication or service failure");
    return r;
  }
}
