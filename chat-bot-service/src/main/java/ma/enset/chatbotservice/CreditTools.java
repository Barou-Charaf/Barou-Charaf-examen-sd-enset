package ma.enset.chatbotservice;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;

public interface CreditTools {
  String submit(String verifiedOwner, BigDecimal amount, int duration, String confirmationId);

  JsonNode track(String verifiedOwner);
}
