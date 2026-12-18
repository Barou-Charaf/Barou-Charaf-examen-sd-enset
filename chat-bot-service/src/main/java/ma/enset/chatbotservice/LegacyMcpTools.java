package ma.enset.chatbotservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.springframework.ai.tool.*;
import org.springframework.ai.tool.definition.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;

@Configuration
public class LegacyMcpTools {
  @Bean
  public ToolCallbackProvider legacyTools(
      McpHttpClient client,
      McpJwtSigner signer,
      ObjectMapper json,
      @Value("${legacy.mcp.beneficiaries:http://localhost:8081/mcp}") String beneficiaries,
      @Value("${legacy.mcp.transfers:http://localhost:8082/mcp}") String transfers) {
    return new ToolCallbackProvider() {
      private ToolCallback[] cached = new ToolCallback[0];
      private long checked;

      public synchronized ToolCallback[] getToolCallbacks() {
        if (System.currentTimeMillis() - checked < 15000) return cached;
        List<ToolCallback> callbacks = new ArrayList<>();
        try {
          for (String url : List.of(beneficiaries, transfers)) {
            var listed =
                client.exchange(
                    url,
                    signer.issue("chat-service", "legacy-mcp", "legacy.read", Map.of()),
                    "tools/list",
                    Map.of());
            for (var tool : listed.path("tools")) {
              String name = tool.path("name").asText();
              if (!Set.of("list_beneficiaries", "get_beneficiary", "list_transfers", "get_transfer")
                  .contains(name)) continue;
              var definition =
                  DefaultToolDefinition.builder()
                      .name(name)
                      .description(tool.path("description").asText())
                      .inputSchema(tool.path("inputSchema").toString())
                      .build();
              callbacks.add(
                  new ToolCallback() {
                    public ToolDefinition getToolDefinition() {
                      return definition;
                    }

                    public String call(String input) {
                      try {
                        return client
                            .tool(
                                url,
                                signer.issue("chat-service", "legacy-mcp", "legacy.read", Map.of()),
                                name,
                                json.readValue(
                                    input,
                                    new com.fasterxml.jackson.core.type.TypeReference<
                                        Map<String, Object>>() {}))
                            .toString();
                      } catch (Exception e) {
                        throw new IllegalStateException("MCP read unavailable");
                      }
                    }
                  });
            }
          }
          cached = callbacks.toArray(ToolCallback[]::new);
        } catch (Exception e) {
          cached = new ToolCallback[0];
        }
        checked = System.currentTimeMillis();
        return cached;
      }
    };
  }
}
