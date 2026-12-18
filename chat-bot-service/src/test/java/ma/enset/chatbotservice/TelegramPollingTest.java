package ma.enset.chatbotservice;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.*;
import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.util.*;
import org.junit.jupiter.api.Test;

class TelegramPollingTest {
  @Test
  void ignoresGroupsAndMismatchedSenderButUsesPrivateSenderFromTelegram() throws Exception {
    var conversations = mock(TelegramConversations.class);
    var updates = mock(TelegramUpdateRepository.class);
    var json = new ObjectMapper();
    var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    var calls = new ArrayList<String>();
    server.createContext(
        "/bottest/",
        x -> {
          String method = x.getRequestURI().getPath().substring("/bottest/".length());
          calls.add(method);
          String body =
              method.equals("getUpdates")
                  ? """
{"ok":true,"result":[
{"update_id":1,"message":{"from":{"id":10},"chat":{"id":20,"type":"private"},"text":"/credit"}},
{"update_id":2,"message":{"from":{"id":10},"chat":{"id":10,"type":"group"},"text":"/credit"}},
{"update_id":3,"message":{"from":{"id":10},"chat":{"id":10,"type":"private"},"text":"/credit"}}]}
"""
                  : "{\"ok\":true,\"result\":true}";
          byte[] bytes = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
          x.getResponseHeaders().add("Content-Type", "application/json");
          x.sendResponseHeaders(200, bytes.length);
          x.getResponseBody().write(bytes);
          x.close();
        });
    server.start();
    when(conversations.handle(3, 10, "/credit", false))
        .thenReturn(new TelegramConversations.Answer("Montant ?", null));
    try {
      new TelegramPolling(
              "test",
              "http://127.0.0.1:" + server.getAddress().getPort(),
              json,
              conversations,
              updates)
          .poll();
      verify(conversations).handle(3, 10, "/credit", false);
      verifyNoMoreInteractions(conversations);
      verify(updates, times(2)).save(any());
      assertThat(calls).containsExactly("getUpdates", "sendMessage");
    } finally {
      server.stop(0);
    }
  }
}
