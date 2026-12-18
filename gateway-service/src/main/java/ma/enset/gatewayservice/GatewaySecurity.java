package ma.enset.gatewayservice;

import ma.enset.common.JwtSupport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.*;
import org.springframework.security.web.server.SecurityWebFilterChain;

@Configuration
public class GatewaySecurity {
  @Bean
  ReactiveJwtDecoder jwtDecoder(
      @Value("${security.issuer-uri:http://localhost:8180/realms/ebank}") String issuer,
      @Value(
              "${security.jwk-set-uri:http://localhost:8180/realms/ebank/protocol/openid-connect/certs}")
          String jwks) {
    var decoder = NimbusReactiveJwtDecoder.withJwkSetUri(jwks).build();
    decoder.setJwtValidator(JwtSupport.validator(issuer, "banking-api"));
    return decoder;
  }

  @Bean
  SecurityWebFilterChain webSecurity(ServerHttpSecurity http) {
    return http.csrf(c -> c.disable())
        .authorizeExchange(
            a ->
                a.pathMatchers("/actuator/health", "/actuator/health/**")
                    .permitAll()
                    .pathMatchers("/api/advisor/**")
                    .hasRole("ADVISOR")
                    .pathMatchers("/api/**")
                    .hasAnyRole("CLIENT", "ADVISOR")
                    .anyExchange()
                    .denyAll())
        .oauth2ResourceServer(
            o ->
                o.jwt(
                    j ->
                        j.jwtAuthenticationConverter(
                            new ReactiveJwtAuthenticationConverterAdapter(JwtSupport.converter()))))
        .build();
  }
}
