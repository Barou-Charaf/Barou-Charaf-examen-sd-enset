package ma.enset.chatbotservice;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.net.InetSocketAddress;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.definition.DefaultToolDefinition;
import static org.assertj.core.api.Assertions.*;
class BankingChatServiceTest {
    @Test void missingKeyIsExplicit() {
        var service=new BankingChatService(new ChatConfiguration.ModelAccess(Optional.empty()),()->new ToolCallback[0]);
        assertThat(service.configured()).isFalse();
        assertThatThrownBy(()->service.answer("Liste les virements")).hasMessage("OPENAI_NOT_CONFIGURED");
    }
    @Test void performsToolCallWithSimulatedProvider() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var requests=new AtomicInteger();var toolCalls=new AtomicInteger();var bodies=new ArrayList<String>();
        server.createContext("/v1/chat/completions",exchange->{
            bodies.add(new String(exchange.getRequestBody().readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
            int number=requests.incrementAndGet();
            String message=number==1 ? "\"content\":null,\"tool_calls\":[{\"id\":\"call_1\",\"type\":\"function\",\"function\":{\"name\":\"list_transfers\",\"arguments\":\"{}\"}}]" : "\"content\":\"Le virement de 150 DH est EXECUTED.\"";
            String json="{\"id\":\"mock\",\"object\":\"chat.completion\",\"created\":1,\"model\":\"mock\",\"choices\":[{\"index\":0,\"message\":{\"role\":\"assistant\","+message+"},\"finish_reason\":\""+(number==1?"tool_calls":"stop")+"\"}]}";
            byte[] bytes=json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type","application/json");exchange.sendResponseHeaders(200,bytes.length);exchange.getResponseBody().write(bytes);exchange.close();
        });server.start();
        try {
            ToolCallback callback=new ToolCallback() {
                public org.springframework.ai.tool.definition.ToolDefinition getToolDefinition() {
                    return DefaultToolDefinition.builder().name("list_transfers").description("Lecture seule").inputSchema("{\"type\":\"object\",\"properties\":{}}").build();
                }
                public String call(String input) { toolCalls.incrementAndGet();return "{\"amount\":150,\"status\":\"EXECUTED\"}"; }
            };
            // Quatre outils distincts, comme les deux serveurs MCP réels.
            List<ToolCallback> tools=new ArrayList<>();tools.add(callback);
            for(String name:List.of("get_transfer","list_beneficiaries","get_beneficiary")) tools.add(new ToolCallback(){
                public org.springframework.ai.tool.definition.ToolDefinition getToolDefinition(){return DefaultToolDefinition.builder().name(name).description("Lecture").inputSchema("{\"type\":\"object\",\"properties\":{}}").build();}
                public String call(String input){return "{}";}
            });
            var model=OpenAiChatModel.builder().openAiApi(OpenAiApi.builder().apiKey("test-only")
                .baseUrl("http://127.0.0.1:"+server.getAddress().getPort()).build()).build();
            var service=new BankingChatService(new ChatConfiguration.ModelAccess(Optional.of(model)),()->tools.toArray(ToolCallback[]::new));
            assertThat(service.answer("Quel est l'état du virement ?")).contains("150","EXECUTED");
            assertThat(requests.get()).isEqualTo(2);assertThat(toolCalls.get()).isEqualTo(1);
            assertThat(bodies.get(1)).contains("EXECUTED");
        } finally { server.stop(0); }
    }
}
