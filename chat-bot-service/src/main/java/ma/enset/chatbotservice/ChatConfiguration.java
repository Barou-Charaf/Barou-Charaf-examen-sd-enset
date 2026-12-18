package ma.enset.chatbotservice;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import java.util.Optional;
@Configuration
public class ChatConfiguration {
    public record ModelAccess(Optional<ChatModel> model) {}
    @Bean public ModelAccess configuredChatModel(@Value("${OPENAI_API_KEY:}") String key,
            @Value("${OPEN_AI_API:}") String alias,
            @Value("${chat.model:gpt-4o-mini}") String model) {
        if(key.isBlank()) key = alias;
        if(key.isBlank()) return new ModelAccess(Optional.empty());
        return new ModelAccess(Optional.of(OpenAiChatModel.builder().openAiApi(OpenAiApi.builder().apiKey(key).build())
            .defaultOptions(OpenAiChatOptions.builder().model(model).temperature(0.0).maxTokens(1000).build()).build()));
    }
}
