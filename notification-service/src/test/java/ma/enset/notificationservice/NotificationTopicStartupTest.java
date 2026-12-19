package ma.enset.notificationservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import ma.enset.common.CreditEvent;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.kafka.KafkaProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;

/** A consumer starting first must not auto-create a one-partition topic. */
@SpringBootTest(properties = {
    "spring.config.import=file:../config-repo/notification-service.properties",
    "spring.datasource.url=jdbc:h2:mem:notification-startup;DB_CLOSE_DELAY=-1",
    "spring.datasource.username=sa",
    "spring.datasource.password=",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.kafka.properties.security.protocol=PLAINTEXT",
    "spring.kafka.listener.auto-startup=false"
})
@EmbeddedKafka(
    partitions = 3,
    bootstrapServersProperty = "spring.kafka.bootstrap-servers",
    brokerProperties = {"auto.create.topics.enable=true", "num.partitions=1"})
@DirtiesContext
class NotificationTopicStartupTest {
  private static final String TOPIC = "credit.decision.v1";
  @Autowired KafkaProperties properties;
  @Autowired EmbeddedKafkaBroker broker;
  @Autowired KafkaListenerEndpointRegistry registry;
  @Autowired KafkaTemplate<String, String> kafka;
  @Autowired NotificationRepository notifications;
  @Autowired ObjectMapper json;

  @Test
  void consumerStartingBeforeTopicCreationReceivesEveryPartition() throws Exception {
    // Load the actual production consumer setting, not a test-only override.
    assertThat(properties.getConsumer().getProperties())
        .containsEntry("allow.auto.create.topics", "false");
    try (var admin = Admin.create(Map.of(
        AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, broker.getBrokersAsString()))) {
      registry.start();
      await().during(Duration.ofSeconds(2)).atMost(Duration.ofSeconds(15))
          .untilAsserted(() -> assertThat(admin.listTopics().names().get(5, TimeUnit.SECONDS))
              .doesNotContain(TOPIC));

      // Simulate the credit service's KafkaAdmin creating all three partitions at once.
      admin.createTopics(List.of(new NewTopic(TOPIC, 3, (short) 1)))
          .all().get(10, TimeUnit.SECONDS);
      await().atMost(Duration.ofSeconds(30)).until(() -> registry.getListenerContainers().stream()
          .mapToInt(c -> c.getAssignedPartitions() == null ? 0 : c.getAssignedPartitions().size())
          .sum() == 3);

      for (int partition = 0; partition < 3; partition++) {
        var now = Instant.now();
        var event = new CreditEvent(1, UUID.randomUUID(), "CREDIT_DECIDED",
            "CR-" + UUID.randomUUID(), "startup-client", new BigDecimal("1200"), 12,
            "ACCEPTED", "Startup partition verification", now.minusSeconds(60), now, now);
        kafka.send(TOPIC, partition, event.reference(), json.writeValueAsString(event))
            .get(10, TimeUnit.SECONDS);
      }
      await().atMost(Duration.ofSeconds(30)).untilAsserted(() ->
          assertThat(notifications.findByOwnerIdOrderByDecidedAtDesc("startup-client"))
              .hasSize(3));
    }
  }
}
