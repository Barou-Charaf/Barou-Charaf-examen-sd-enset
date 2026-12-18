package ma.enset.chatbotservice;

import com.fasterxml.jackson.databind.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "telegram.bot.enabled", havingValue = "true")
public class TelegramPolling {
  private final String token;
  private final String base;
  private final ObjectMapper json;
  private final TelegramConversations conversations;
  private final TelegramUpdateRepository updates;
  private final HttpClient http =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

  public TelegramPolling(
      @Value("${telegram.bot.token}") String token,
      @Value("${telegram.api-base:https://api.telegram.org}") String base,
      ObjectMapper json,
      TelegramConversations conversations,
      TelegramUpdateRepository updates) {
    this.token = token;
    this.base = base;
    this.json = json;
    this.conversations = conversations;
    this.updates = updates;
    if (token.isBlank()) throw new IllegalArgumentException("Telegram token missing");
  }

  @Scheduled(fixedDelay = 1000, initialDelay = 3000)
  public void poll() {
    try {
      Long latest = updates.latest();
      var response =
          call(
              "getUpdates",
              Map.of(
                  "offset",
                  latest == null ? 0 : latest + 1,
                  "timeout",
                  20,
                  "allowed_updates",
                  List.of("message", "callback_query")));
      for (var update : response.path("result")) {
        boolean callback = update.has("callback_query");
        var content = callback ? update.path("callback_query") : update.path("message");
        var message = callback ? content.path("message") : content;
        long user = content.path("from").path("id").asLong();
        long chat = message.path("chat").path("id").asLong();
        if (user == 0
            || user != chat
            || !"private".equals(message.path("chat").path("type").asText())
            || content.path("from").path("is_bot").asBoolean()) {
          updates.save(new TelegramUpdate(update.path("update_id").asLong()));
          continue;
        }
        String text = callback ? content.path("data").asText() : content.path("text").asText();
        var answer = conversations.handle(update.path("update_id").asLong(), user, text, callback);
        if (callback)
          call("answerCallbackQuery", Map.of("callback_query_id", content.path("id").asText()));
        if (answer != null) {
          Map<String, Object> outgoing = new HashMap<>();
          outgoing.put("chat_id", chat);
          outgoing.put("text", answer.text());
          if (answer.confirmationId() != null)
            outgoing.put(
                "reply_markup",
                Map.of(
                    "inline_keyboard",
                    List.of(
                        List.of(
                            Map.of(
                                "text",
                                "Confirmer la demande",
                                "callback_data",
                                "confirm:" + answer.confirmationId())))));
          call("sendMessage", outgoing);
        }
      }
    } catch (Exception e) {
      LoggerFactory.getLogger(getClass())
          .warn(
              "Telegram polling unavailable; retrying. Details intentionally omitted to protect"
                  + " credentials.");
    }
  }

  private JsonNode call(String method, Map<String, Object> payload) throws Exception {
    var request =
        HttpRequest.newBuilder(URI.create(base + "/bot" + token + "/" + method))
            .timeout(Duration.ofSeconds(30))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)))
            .build();
    var response = http.send(request, HttpResponse.BodyHandlers.ofString());
    if (response.statusCode() != 200)
      throw new IllegalStateException("Telegram service unavailable");
    var data = json.readTree(response.body());
    if (!data.path("ok").asBoolean()) throw new IllegalStateException("Telegram request refused");
    return data;
  }
}
