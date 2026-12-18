package ma.enset.creditservice;

import org.axonframework.commandhandling.CommandExecutionException;

public class CreditException extends CommandExecutionException {
  public CreditException(String code) {
    super(code, null, code);
  }
}
