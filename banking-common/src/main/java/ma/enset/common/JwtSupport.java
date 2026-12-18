package ma.enset.common;

import java.util.*;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.*;

public final class JwtSupport {
  private JwtSupport() {}

  public static OAuth2TokenValidator<Jwt> validator(String issuer, String audience) {
    return new DelegatingOAuth2TokenValidator<>(
        JwtValidators.createDefaultWithIssuer(issuer),
        jwt ->
            jwt.getAudience().contains(audience)
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "Invalid audience", null)));
  }

  public static JwtDecoder decoder(String issuer, String jwks, String audience) {
    var decoder = NimbusJwtDecoder.withJwkSetUri(jwks).build();
    decoder.setJwtValidator(validator(issuer, audience));
    return decoder;
  }

  public static Converter<Jwt, Collection<GrantedAuthority>> authorities() {
    return jwt -> {
      Set<GrantedAuthority> authorities = new HashSet<>();
      Map<String, Object> realm = jwt.getClaimAsMap("realm_access");
      if (realm != null && realm.get("roles") instanceof Collection<?> roles)
        roles.forEach(role -> authorities.add(new SimpleGrantedAuthority("ROLE_" + role)));
      String scope = jwt.getClaimAsString("scope");
      if (scope != null)
        for (String value : scope.split(" "))
          authorities.add(new SimpleGrantedAuthority("SCOPE_" + value));
      return authorities;
    };
  }

  public static JwtAuthenticationConverter converter() {
    var converter = new JwtAuthenticationConverter();
    converter.setJwtGrantedAuthoritiesConverter(authorities());
    return converter;
  }
}
