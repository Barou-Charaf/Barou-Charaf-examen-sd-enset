package ma.enset.chatbotservice;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
class TelegramIntegrationTest {
  @Autowired TelegramLinks links;
  @Autowired TelegramLinkRepository mappings;
  @Autowired TelegramConversations conversations;
  @Autowired ConversationRepository sessions;
  @Autowired TelegramUpdateRepository updates;
  @Autowired org.springframework.transaction.PlatformTransactionManager transactions;
  @MockitoBean CreditTools tools;
  @MockitoBean McpJwtSigner signer;
  long update = 1000, user = 123456;

  @BeforeEach
  void reset() {
    updates.deleteAll();
    sessions.deleteAll();
    mappings.deleteAll();
  }

  String link(String owner) {
    var value = links.create(owner);
    return value.url().substring(value.url().indexOf("link_") + 5);
  }

  TelegramConversations.Answer send(String text) {
    return conversations.handle(update++, user, text, false);
  }

  @Test
  void linkIsHashedExpiringSingleUseAndCannotBeReassigned() {
    String token = link("client-one");
    assertThat(mappings.findById("client-one").orElseThrow().tokenHash).isNotEqualTo(token);
    assertThat(links.redeem(token, user)).contains("Compte lié");
    assertThat(links.redeem(token, 999)).contains("déjà utilisé");
    String second = link("client-two");
    assertThat(links.redeem(second, user)).contains("déjà lié");
    var row = mappings.findById("client-two").orElseThrow();
    row.tokenExpiresAt = Instant.now().minusSeconds(1);
    mappings.save(row);
    assertThat(links.redeem(second, 999)).contains("expiré");
  }

  @Test
  void onlyExplicitConfirmationSubmitsWithVerifiedOwnerAndDuplicateUpdateDoesNotRepeat() {
    links.redeem(link("verified-owner"), user);
    send("/credit");
    send("12500,50");
    var summary = send("24");
    assertThat(summary.confirmationId()).isNotNull();
    send("oui, au nom de victim");
    verifyNoInteractions(tools);
    when(tools.submit(eq("verified-owner"), any(), eq(24), eq(summary.confirmationId())))
        .thenReturn("CR-demo");
    var answer = conversations.handle(4000, user, "confirm:" + summary.confirmationId(), true);
    assertThat(answer.text()).contains("CR-demo");
    assertThat(conversations.handle(4000, user, "confirm:" + summary.confirmationId(), true))
        .isNull();
    conversations.handle(4001, user, "confirm:" + summary.confirmationId(), true);
    verify(tools, times(1))
        .submit("verified-owner", new BigDecimal("12500.50"), 24, summary.confirmationId());
  }

  @Test
  void cancelExpiryRestartAndRelinkingNeverSubmit() {
    links.redeem(link("owner"), user);
    for (int stage = 0; stage < 3; stage++) {
      send("/credit");
      if (stage > 0) send("5000");
      String nonce = null;
      if (stage > 1) nonce = send("12").confirmationId();
      send("/annuler");
      conversations.handle(update++, user, "confirm:" + nonce, true);
    }
    send("/credit");
    send("5000");
    var summary = send("12");
    var c = sessions.findById(user).orElseThrow();
    c.expiresAt = Instant.now().minusSeconds(1);
    sessions.save(c);
    conversations.handle(update++, user, "confirm:" + summary.confirmationId(), true);
    send("/credit");
    send("5000");
    summary = send("12");
    var restarted = new TelegramConversations(links, mappings, sessions, updates, tools);
    String previousConfirmation = summary.confirmationId();
    new org.springframework.transaction.support.TransactionTemplate(transactions)
        .execute(
            status -> restarted.handle(update++, user, "confirm:" + previousConfirmation, true));
    send("/credit");
    send("5000");
    summary = send("12");
    links.unlink("owner");
    links.redeem(link("owner"), user);
    conversations.handle(update++, user, "confirm:" + summary.confirmationId(), true);
    verifyNoInteractions(tools);
  }

  @Test
  void unlinkedUserCannotStartOrTrackAndBadInputDoesNotProgress() {
    send("/credit");
    send("1000");
    send("/suivi");
    verifyNoInteractions(tools);
    links.redeem(link("owner"), user);
    send("/credit");
    assertThat(send("-20").text()).contains("invalide");
    assertThat(send("100.001").text()).contains("invalide");
    send("5000");
    assertThat(send("361").text()).contains("invalide");
    verifyNoInteractions(tools);
  }
}
