package ma.enset.beneficiaryservice;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.util.List;

@Configuration
public class OpenApiConfiguration {
    @Bean
    public OpenAPI apiDocumentation() {
        return new OpenAPI().info(new Info().title("API Bénéficiaires — POC bancaire").version("1.0")
            .description("Utiliser Try it out puis Execute. Les projections sont asynchrones : patienter brièvement avant une lecture. Les validations bancaires sont simulées."))
            .servers(List.of(new Server().url("/").description("Service courant")));
    }
}
