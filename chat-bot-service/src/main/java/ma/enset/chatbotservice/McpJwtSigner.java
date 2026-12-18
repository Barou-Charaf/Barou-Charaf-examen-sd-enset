package ma.enset.chatbotservice;

import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.*;
import java.time.Instant;
import java.util.*;
import ma.enset.common.McpKeys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class McpJwtSigner {
  private final java.security.interfaces.RSAPrivateKey key;

  public McpJwtSigner(@Value("${mcp.private-key:.local-secrets/mcp-private.pem}") String file) {
    key = McpKeys.privateKey(file);
  }

  public String issue(String subject, String audience, String scope, Map<String, Object> claims) {
    try {
      var now = Instant.now();
      var builder =
          new JWTClaimsSet.Builder()
              .issuer("ebank-chatbot")
              .subject(subject)
              .audience(audience)
              .issueTime(Date.from(now))
              .expirationTime(Date.from(now.plusSeconds(45)))
              .jwtID(UUID.randomUUID().toString())
              .claim("scope", scope);
      claims.forEach(builder::claim);
      var jwt =
          new SignedJWT(
              new JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT).build(),
              builder.build());
      jwt.sign(new RSASSASigner(key));
      return jwt.serialize();
    } catch (JOSEException e) {
      throw new IllegalStateException("MCP authorization unavailable");
    }
  }
}
