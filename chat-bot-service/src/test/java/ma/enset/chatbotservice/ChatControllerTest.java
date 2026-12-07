package ma.enset.chatbotservice;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
class ChatControllerTest {
    private org.springframework.test.web.servlet.MockMvc mvc() {
        return MockMvcBuilders.standaloneSetup(new ChatController(new BankingChatService(
            new ChatConfiguration.ModelAccess(Optional.empty()),()->new ToolCallback[0]))).build();
    }
    @Test void refusesBlankQuestion() throws Exception {
        mvc().perform(post("/api/chat").contentType("application/json").content("{\"message\":\" \"}")).andExpect(status().isBadRequest());
    }
    @Test void missingKeyReturns503() throws Exception {
        mvc().perform(post("/api/chat").contentType("application/json").content("{\"message\":\"Liste les virements\"}"))
            .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.detail").value("OPENAI_NOT_CONFIGURED"));
    }
    @Test void statusDoesNotExposeSecret() throws Exception {
        mvc().perform(get("/api/chat/status")).andExpect(status().isOk()).andExpect(jsonPath("$.openAiConfigured").value(false)).andExpect(jsonPath("$.readOnly").value(true));
    }
}
