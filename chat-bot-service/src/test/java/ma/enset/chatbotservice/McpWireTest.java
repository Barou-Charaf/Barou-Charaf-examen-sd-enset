package ma.enset.chatbotservice;

import static org.assertj.core.api.Assertions.*;

import com.fasterxml.jackson.databind.*;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.math.BigDecimal;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.security.interfaces.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class McpWireTest {
  @TempDir Path temp;

  @Test
  void transportSignsVerifiedIdentityAndBindsConfirmationWithoutIdentityArguments()
      throws Exception {
    var generator = KeyPairGenerator.getInstance("RSA");
    generator.initialize(2048);
    var keys = generator.generateKeyPair();
    var file = temp.resolve("private.pem");
    Files.writeString(
        file,
        "-----BEGIN PRIVATE KEY-----\n"
            + Base64.getMimeEncoder(64, new byte[] {'\n'})
                .encodeToString(keys.getPrivate().getEncoded())
            + "\n-----END PRIVATE KEY-----");
    var json = new ObjectMapper();
    var received = new AtomicReference<JsonNode>();
    var identity = new AtomicReference<SignedJWT>();
    var failure = new AtomicReference<Throwable>();
    var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext(
        "/mcp/credit",
        exchange -> {
          try {
            var jwt =
                SignedJWT.parse(
                    exchange.getRequestHeaders().getFirst("Authorization").substring(7));
            if (!jwt.verify(new RSASSAVerifier((RSAPublicKey) keys.getPublic())))
              throw new IllegalArgumentException("signature");
            identity.set(jwt);
            var request = json.readTree(exchange.getRequestBody());
            String method = request.path("method").asText();
            if (method.equals("notifications/initialized")) {
              exchange.sendResponseHeaders(202, -1);
              return;
            }
            Object result =
                Map.of(
                    "protocolVersion",
                    "2025-03-26",
                    "capabilities",
                    Map.of(),
                    "serverInfo",
                    Map.of("name", "test", "version", "1"));
            if (method.equals("tools/call")) {
              received.set(request.path("params"));
              result =
                  Map.of(
                      "content",
                      List.of(Map.of("type", "text", "text", "{\"reference\":\"CR-confirmed\"}")),
                      "isError",
                      false);
            }
            byte[] body =
                json.writeValueAsBytes(
                    Map.of("jsonrpc", "2.0", "id", request.path("id").asInt(), "result", result));
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
          } catch (Throwable e) {
            failure.set(e);
            exchange.sendResponseHeaders(500, -1);
          } finally {
            exchange.close();
          }
        });
    server.start();
    try {
      var tools =
          new McpCreditTools(
              new McpHttpClient(json),
              new McpJwtSigner(file.toString()),
              "http://127.0.0.1:" + server.getAddress().getPort() + "/mcp/credit");
      String confirmation = UUID.randomUUID().toString();
      assertThat(tools.submit("verified-sub", new BigDecimal("4200.50"), 18, confirmation))
          .isEqualTo("CR-confirmed");
      assertThat(failure.get()).isNull();
      var claims = identity.get().getJWTClaimsSet();
      assertThat(claims.getSubject()).isEqualTo("verified-sub");
      assertThat(claims.getAudience()).containsExactly("credit-mcp");
      assertThat(claims.getStringClaim("scope")).isEqualTo("credit.submit");
      assertThat(claims.getStringClaim("confirmationId")).isEqualTo(confirmation);
      assertThat(claims.getStringClaim("amount")).isEqualTo("4200.50");
      assertThat(received.get().path("arguments").size()).isEqualTo(2);
      assertThat(received.get().path("arguments").has("ownerId")).isFalse();
      tools.track("verified-sub");
      assertThat(identity.get().getJWTClaimsSet().getStringClaim("scope")).isEqualTo("credit.read");
      assertThat(received.get().path("arguments").size()).isZero();
    } finally {
      server.stop(0);
    }
  }
}
