package ma.enset.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableMethodSecurity
public class MvcSecurity {
  @Bean
  public JwtDecoder jwtDecoder(
      @Value("${security.issuer-uri:http://localhost:8180/realms/ebank}") String issuer,
      @Value(
              "${security.jwk-set-uri:http://localhost:8180/realms/ebank/protocol/openid-connect/certs}")
          String jwks) {
    return JwtSupport.decoder(issuer, jwks, "banking-api");
  }

  @Bean
  @Order(1)
  @ConditionalOnProperty(name = "security.mcp-enabled", havingValue = "true", matchIfMissing = true)
  public SecurityFilterChain mcpSecurity(
      HttpSecurity http,
      @Value("${security.mcp-public-key:.local-secrets/mcp-public.pem}") String key,
      @Value("${security.mcp-audience:legacy-mcp}") String audience)
      throws Exception {
    var decoder = NimbusJwtDecoder.withPublicKey(McpKeys.publicKey(key)).build();
    decoder.setJwtValidator(JwtSupport.validator("ebank-chatbot", audience));
    return http.securityMatcher("/mcp", "/mcp/**")
        .csrf(csrf -> csrf.disable())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(a -> a.anyRequest().authenticated())
        .oauth2ResourceServer(
            o -> o.jwt(j -> j.decoder(decoder).jwtAuthenticationConverter(JwtSupport.converter())))
        .build();
  }

  @Bean
  @Order(2)
  public SecurityFilterChain apiSecurity(HttpSecurity http, JwtDecoder jwtDecoder)
      throws Exception {
    return http.csrf(csrf -> csrf.disable())
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            a ->
                a.requestMatchers(
                        "/actuator/health",
                        "/actuator/health/**",
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html")
                    .permitAll()
                    .requestMatchers("/mcp", "/mcp/**")
                    .denyAll()
                    .anyRequest()
                    .hasAnyRole("CLIENT", "ADVISOR"))
        .oauth2ResourceServer(
            o ->
                o.jwt(
                    j -> j.decoder(jwtDecoder).jwtAuthenticationConverter(JwtSupport.converter())))
        .build();
  }
}
