package ma.enset.notificationservice;

import static org.assertj.core.api.Assertions.*;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import ma.enset.common.CreditEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@EmbeddedKafka(
    partitions = 1,
    topics = "credit.decision.v1",
    bootstrapServersProperty = "spring.kafka.bootstrap-servers")
@DirtiesContext
class NotificationIntegrationTest {
  @Autowired KafkaTemplate<String, String> kafka;
  @Autowired KafkaListenerEndpointRegistry registry;
  @Autowired NotificationRepository repository;
  @Autowired NotificationStore store;
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  CreditEvent event(String owner) {
    var now = Instant.now();
    return new CreditEvent(
        1,
        UUID.randomUUID(),
        "CREDIT_DECIDED",
        "CR-" + UUID.randomUUID(),
        owner,
        new BigDecimal("3000"),
        12,
        "ACCEPTED",
        "Dossier validé",
        now.minusSeconds(3600),
        now,
        now);
  }

  @Test
  void recoversAfterConsumerDowntimeAndDeduplicatesBeforeAcknowledging() throws Exception {
    var e = event("owner");
    String payload = json.writeValueAsString(e);
    kafka.send("credit.decision.v1", e.reference(), payload).get();
    kafka.send("credit.decision.v1", e.reference(), payload).get();
    assertThat(repository.existsById(e.eventId())).isFalse();
    registry.getListenerContainers().forEach(c -> c.start());
    await().atMost(Duration.ofSeconds(30)).until(() -> repository.existsById(e.eventId()));
    registry.getListenerContainers().forEach(c -> c.stop());
    var later = event("owner");
    kafka.send("credit.decision.v1", later.reference(), json.writeValueAsString(later)).get();
    assertThat(repository.existsById(later.eventId())).isFalse();
    registry.getListenerContainers().forEach(c -> c.start());
    await().atMost(Duration.ofSeconds(30)).until(() -> repository.existsById(later.eventId()));
    assertThat(repository.findByOwnerIdOrderByDecidedAtDesc("owner")).hasSize(2);
    mvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
    mvc.perform(
            get("/api/notifications")
                .with(
                    jwt()
                        .jwt(j -> j.subject("other"))
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
        .andExpect(status().isOk())
        .andExpect(content().json("[]"));
    mvc.perform(
            patch("/api/notifications/" + e.eventId() + "/read")
                .with(
                    jwt()
                        .jwt(j -> j.subject("other"))
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
        .andExpect(status().isNotFound());
    mvc.perform(
            patch("/api/notifications/" + e.eventId() + "/read")
                .with(
                    jwt()
                        .jwt(j -> j.subject("owner"))
                        .authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
        .andExpect(status().isNoContent());
    assertThat(repository.findById(e.eventId()).orElseThrow().readAt).isNotNull();
    store.accept(e);
    assertThat(repository.findByOwnerIdOrderByDecidedAtDesc("owner")).hasSize(2);
  }
}
