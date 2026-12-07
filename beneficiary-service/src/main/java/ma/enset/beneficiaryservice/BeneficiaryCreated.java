package ma.enset.beneficiaryservice;

import java.util.UUID;
public record BeneficiaryCreated(UUID id, String lastName, String firstName, String rib, PersonType personType) {}
