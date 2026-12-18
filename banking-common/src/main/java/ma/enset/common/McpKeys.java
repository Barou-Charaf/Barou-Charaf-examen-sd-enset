package ma.enset.common;

import java.nio.file.*;
import java.security.*;
import java.security.interfaces.*;
import java.security.spec.*;
import java.util.Base64;

public final class McpKeys {
  private McpKeys() {}

  private static byte[] bytes(String file) throws Exception {
    String pem =
        Files.readString(Path.of(file)).replaceAll("-----[^-]+-----", "").replaceAll("\\s", "");
    return Base64.getDecoder().decode(pem);
  }

  public static RSAPublicKey publicKey(String file) {
    try {
      return (RSAPublicKey)
          KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(bytes(file)));
    } catch (Exception e) {
      throw new IllegalStateException("MCP public key unavailable; run scripts/init-env.py");
    }
  }

  public static RSAPrivateKey privateKey(String file) {
    try {
      return (RSAPrivateKey)
          KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(bytes(file)));
    } catch (Exception e) {
      throw new IllegalStateException("MCP private key unavailable; run scripts/init-env.py");
    }
  }
}
