package ma.enset.beneficiaryservice;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
@Configuration
public class McpToolsConfiguration {
    @Bean public ToolCallbackProvider readTools(McpReadTools tools) {
        return MethodToolCallbackProvider.builder().toolObjects(tools).build();
    }
}
