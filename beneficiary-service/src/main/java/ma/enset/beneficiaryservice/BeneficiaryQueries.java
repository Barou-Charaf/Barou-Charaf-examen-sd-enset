package ma.enset.beneficiaryservice;

import java.util.UUID;
public final class BeneficiaryQueries {
 private BeneficiaryQueries() {}
 public record All() {}
 public record ById(UUID id) {}
}
