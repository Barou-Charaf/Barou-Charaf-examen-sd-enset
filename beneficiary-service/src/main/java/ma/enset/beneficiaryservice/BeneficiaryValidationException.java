package ma.enset.beneficiaryservice;

import org.axonframework.commandhandling.CommandExecutionException;

/** Code stable conservé lors du transport de l'erreur par Axon Server. */
public class BeneficiaryValidationException extends CommandExecutionException {
    public static final String CODE = "INVALID_BENEFICIARY";
    public BeneficiaryValidationException(String message) { super(message, null, CODE); }
}
