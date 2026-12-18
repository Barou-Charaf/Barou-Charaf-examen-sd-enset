package ma.enset.notificationservice;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;

@Configuration
public class OpenApiSecurity {
  @Bean
  OpenApiCustomizer securedApi(
      @Value("${security.issuer-uri:http://localhost:8180/realms/ebank}") String issuer) {
    return api -> {
      if (api.getComponents() == null) api.setComponents(new Components());
      api.getComponents()
          .addSecuritySchemes(
              "keycloak",
              new SecurityScheme()
                  .type(SecurityScheme.Type.OPENIDCONNECT)
                  .openIdConnectUrl(issuer + "/.well-known/openid-configuration"));
      api.addSecurityItem(new SecurityRequirement().addList("keycloak"));
    };
  }
}
