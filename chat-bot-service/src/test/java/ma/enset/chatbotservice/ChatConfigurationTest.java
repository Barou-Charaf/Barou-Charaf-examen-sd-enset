package ma.enset.chatbotservice;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ChatConfigurationTest {
  @Test
  void acceptsOpenAiApiAliasWithoutCallingProvider() {
    var access = new ChatConfiguration().configuredChatModel("", "test-only-key", "gpt-4o-mini");
    assertThat(access.model()).isPresent();
  }

  @Test
  void keepsChatDisabledWhenBothKeysAreEmpty() {
    var access = new ChatConfiguration().configuredChatModel("", "", "gpt-4o-mini");
    assertThat(access.model()).isEmpty();
  }
}
