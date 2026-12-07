package ma.enset.transferservice;

import org.axonframework.commandhandling.CommandExecutionException;
public class TransferException extends CommandExecutionException {
    public TransferException(String code, String message) { super(message, null, code); }
}
