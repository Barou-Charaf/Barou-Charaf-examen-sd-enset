package ma.enset.creditservice;

import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.*;
import java.nio.file.*;
import java.security.*;
import java.security.interfaces.*;
import java.time.*;
import java.util.*;
import org.axonframework.eventsourcing.eventstore.EventStore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class CreditIntegrationTest {
  static final KeyPair KEYS;
  static final Path PUBLIC;

  static {
    try {
      var generator = KeyPairGenerator.getInstance("RSA");
      generator.initialize(2048);
      KEYS = generator.generateKeyPair();
      PUBLIC = Files.createTempFile("mcp-test-", ".pem");
      Files.writeString(
          PUBLIC,
          "-----BEGIN PUBLIC KEY-----\n"
              + Base64.getMimeEncoder(64, new byte[] {'\n'})
                  .encodeToString(KEYS.getPublic().getEncoded())
              + "\n-----END PUBLIC KEY-----");
      PUBLIC.toFile().deleteOnExit();
    } catch (Exception e) {
      throw new ExceptionInInitializerError(e);
    }
  }

  @DynamicPropertySource
  static void config(DynamicPropertyRegistry r) {
    r.add("security.mcp-public-key", () -> PUBLIC.toString());
    r.add("security.mcp-audience", () -> "credit-mcp");
  }

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired CreditRepository credits;
  @Autowired OutboxRepository outbox;
  @Autowired EventStore events;
  @Autowired OutboxPublisher publisher;
  @MockitoBean KafkaTemplate<String, String> kafka;

  static org.springframework.test.web.servlet.request.RequestPostProcessor identity(
      String owner, String role) {
    return jwt().jwt(j -> j.subject(owner)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
  }

  String create(String owner, String id) throws Exception {
    return json.readTree(
            mvc.perform(
                    post("/api/credits")
                        .with(identity(owner, "CLIENT"))
                        .header("Idempotency-Key", id)
                        .contentType("application/json")
                        .content("{\"amount\":25000,\"durationMonths\":24}"))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString())
        .path("reference")
        .asText();
  }

  void projected(String ref) {
    await().atMost(Duration.ofSeconds(20)).until(() -> credits.existsById(ref));
  }

  @Test
  void clientsAreIsolatedAndAdvisorDecisionIsFinal() throws Exception {
    String owner = UUID.randomUUID().toString(),
        id = UUID.randomUUID().toString(),
        ref = create(owner, id);
    projected(ref);
    assertThat(create(owner, id)).isEqualTo(ref);
    assertThat(events.readEvents(ref).asStream().count()).isEqualTo(1);
    mvc.perform(get("/api/credits/" + ref).with(identity(owner, "CLIENT")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("PENDING"))
        .andExpect(jsonPath("$.submittedAt").exists());
    mvc.perform(get("/api/credits/" + ref).with(identity("another-client", "CLIENT")))
        .andExpect(status().isNotFound());
    mvc.perform(get("/api/advisor/credits").with(identity(owner, "CLIENT")))
        .andExpect(status().isForbidden());
    String decision = "{\"status\":\"ACCEPTED\",\"reason\":\"Revenus vérifiés\"}";
    mvc.perform(
            patch("/api/advisor/credits/" + ref + "/decision")
                .with(identity(owner, "CLIENT"))
                .contentType("application/json")
                .content(decision))
        .andExpect(status().isForbidden());
    mvc.perform(
            patch("/api/advisor/credits/" + ref + "/decision")
                .with(identity("advisor", "ADVISOR"))
                .contentType("application/json")
                .content(decision))
        .andExpect(status().isNoContent());
    await()
        .atMost(Duration.ofSeconds(20))
        .until(() -> credits.findById(ref).orElseThrow().decidedAt != null);
    mvc.perform(
            patch("/api/advisor/credits/" + ref + "/decision")
                .with(identity("advisor", "ADVISOR"))
                .contentType("application/json")
                .content(decision.replace("ACCEPTED", "REJECTED")))
        .andExpect(status().isConflict());
    mvc.perform(
            get("/api/advisor/credits?from=2000-01-01&to=2099-12-31&status=ACCEPTED")
                .with(identity("advisor", "ADVISOR")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.averageDecisionSeconds").isNumber());
    mvc.perform(
            get("/api/advisor/credits?from=2099-01-01&to=2000-01-01")
                .with(identity("advisor", "ADVISOR")))
        .andExpect(status().isBadRequest());
  }

  @Test
  void validatesFieldsAndNeverAcceptsCallerSuppliedIdentity() throws Exception {
    mvc.perform(get("/api/credits")).andExpect(status().isUnauthorized());
    for (String body :
        List.of(
            "{\"amount\":0,\"durationMonths\":1}",
            "{\"amount\":100,\"durationMonths\":361}",
            "{\"amount\":100,\"durationMonths\":12,\"ownerId\":\"victim\"}"))
      mvc.perform(
              post("/api/credits")
                  .with(identity("client", "CLIENT"))
                  .header("Idempotency-Key", UUID.randomUUID())
                  .contentType("application/json")
                  .content(body))
          .andExpect(status().isBadRequest());
    mvc.perform(
            post("/api/credits")
                .with(identity("advisor", "ADVISOR"))
                .header("Idempotency-Key", UUID.randomUUID())
                .contentType("application/json")
                .content("{\"amount\":100,\"durationMonths\":12}"))
        .andExpect(status().isForbidden());
  }

  String token(String subject, String scope, String audience, Instant expiry, String confirmation)
      throws Exception {
    var claims =
        new JWTClaimsSet.Builder()
            .issuer("ebank-chatbot")
            .subject(subject)
            .audience(audience)
            .issueTime(new Date())
            .expirationTime(Date.from(expiry))
            .claim("scope", scope)
            .claim("amount", "25000.00")
            .claim("durationMonths", 24)
            .claim("confirmationId", confirmation)
            .build();
    var signed = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256), claims);
    signed.sign(new RSASSASigner((RSAPrivateKey) KEYS.getPrivate()));
    return signed.serialize();
  }

  String call(String args) {
    return "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":\"submit_credit\",\"arguments\":"
        + args
        + "}}";
  }

  @Test
  void mcpRequiresSignedBoundCapabilityAndDeduplicatesConfirmation() throws Exception {
    String owner = UUID.randomUUID().toString(),
        confirmation = UUID.randomUUID().toString(),
        good =
            token(
                owner, "credit.submit", "credit-mcp", Instant.now().plusSeconds(45), confirmation),
        args = "{\"amount\":25000,\"durationMonths\":24}";
    mvc.perform(post("/mcp/credit").contentType("application/json").content(call(args)))
        .andExpect(status().isUnauthorized());
    for (String bad :
        List.of(
            token(owner, "credit.submit", "wrong", Instant.now().plusSeconds(45), confirmation),
            token(
                owner,
                "credit.submit",
                "credit-mcp",
                Instant.now().minusSeconds(180),
                confirmation)))
      mvc.perform(
              post("/mcp/credit")
                  .header("Authorization", "Bearer " + bad)
                  .contentType("application/json")
                  .content(call(args)))
          .andExpect(status().isUnauthorized());
    mvc.perform(
            post("/mcp/credit")
                .header("Authorization", "Bearer " + good)
                .contentType("application/json")
                .content(call(args.replace("25000", "1"))))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/mcp/credit")
                .header("Authorization", "Bearer " + good)
                .contentType("application/json")
                .content(call("{\"amount\":25000,\"durationMonths\":24,\"ownerId\":\"victim\"}")))
        .andExpect(jsonPath("$.error.code").value(-32602));
    for (int i = 0; i < 2; i++)
      mvc.perform(
              post("/mcp/credit")
                  .header("Authorization", "Bearer " + good)
                  .contentType("application/json")
                  .content(call(args)))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.result.isError").value(false));
    await()
        .atMost(Duration.ofSeconds(20))
        .until(() -> credits.findAllByOwnerIdOrderBySubmittedAtDesc(owner).size() == 1);
    var c = credits.findAllByOwnerIdOrderBySubmittedAtDesc(owner).get(0);
    assertThat(events.readEvents(c.reference).asStream().count()).isEqualTo(1);
    String tracking =
        "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\",\"params\":{\"name\":\"track_credits\",\"arguments\":{}}}";
    String readToken =
        token(owner, "credit.read", "credit-mcp", Instant.now().plusSeconds(45), confirmation);
    var mine =
        mvc.perform(
                post("/mcp/credit")
                    .header("Authorization", "Bearer " + readToken)
                    .contentType("application/json")
                    .content(tracking))
            .andExpect(status().isOk())
            .andReturn();
    var ownRows =
        json.readTree(
            json.readTree(mine.getResponse().getContentAsString())
                .at("/result/content/0/text")
                .asText());
    assertThat(ownRows.size()).isEqualTo(1);
    assertThat(ownRows.get(0).path("ownerId").asText()).isEqualTo(owner);
    String otherToken =
        token(
            UUID.randomUUID().toString(),
            "credit.read",
            "credit-mcp",
            Instant.now().plusSeconds(45),
            confirmation);
    mvc.perform(
            post("/mcp/credit")
                .header("Authorization", "Bearer " + otherToken)
                .contentType("application/json")
                .content(tracking))
        .andExpect(jsonPath("$.result.content[0].text").value("[]"));
    mvc.perform(
            post("/mcp/credit")
                .header("Authorization", "Bearer " + readToken)
                .contentType("application/json")
                .content(call(args)))
        .andExpect(status().isForbidden());
  }

  @Test
  void outboxPersistsUntilBrokerAcknowledgesAndKeepsSameEventId() throws Exception {
    String ref = create(UUID.randomUUID().toString(), UUID.randomUUID().toString());
    projected(ref);
    await()
        .atMost(Duration.ofSeconds(10))
        .until(() -> outbox.findAll().stream().anyMatch(e -> e.reference.equals(ref)));
    when(kafka.send(anyString(), anyString(), anyString()))
        .thenReturn(
            java.util.concurrent.CompletableFuture.failedFuture(
                new RuntimeException("broker offline")));
    assertThatThrownBy(() -> publisher.publish()).isInstanceOf(Exception.class);
    var before =
        outbox.findAll().stream().filter(e -> e.reference.equals(ref)).findFirst().orElseThrow();
    assertThat(before.published).isFalse();
    when(kafka.send(anyString(), anyString(), anyString()))
        .thenReturn(java.util.concurrent.CompletableFuture.completedFuture(null));
    publisher.publish();
    var after = outbox.findById(before.sequence).orElseThrow();
    assertThat(after.published).isTrue();
    assertThat(after.eventId).isEqualTo(before.eventId);
    verify(kafka, atLeastOnce())
        .send(eq("credit.created.v1"), eq(ref), contains(before.eventId.toString()));
  }
}
