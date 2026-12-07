package ma.enset.transferservice;

import java.util.UUID;
import java.util.List;
public final class TransferQueries {
 private TransferQueries() {}
 public record All() {}
 public record ById(UUID id) {}
 public record Result(List<TransferView> items) {}
}
