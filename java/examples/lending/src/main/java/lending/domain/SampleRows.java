package lending.domain;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.MapperFeature;
import tools.jackson.databind.json.JsonMapper;

/** The Fake data: the memory and the database both start from it. Its days are counted from today. */
@Component
class SampleRows {
    record LoanRow(
            String loanId, String equipmentId, int borrowerId, LocalDate startOn, LocalDate endOn, LoanStatus status, @Nullable LocalDate returnedOn) {
    }

    private record LoanLine(String loanId, String equipmentId, int borrowerId, int start, int end, LoanStatus status, @Nullable Integer returned) {
    }

    private final JsonMapper json = JsonMapper.builder()
            .enable(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS).build();
    private final Today today;

    SampleRows(Today today) {
        this.today = today;
    }

    List<User> users() {
        return load("fake/user.jsonl", User.class);
    }

    List<Equipment> equipments() {
        return load("fake/equipment.jsonl", Equipment.class);
    }

    List<LoanRow> loans() {
        var from = today.get();

        return load("fake/loan.jsonl", LoanLine.class).stream()
                .map(line -> new LoanRow(
                        line.loanId(), line.equipmentId(), line.borrowerId(), from.plusDays(line.start()), from.plusDays(line.end()), line.status(),
                        line.returned() == null ? null : from.plusDays(line.returned())))
                .toList();
    }

    private <T> List<T> load(String path, Class<T> type) {
        return read(path).lines().map(line -> json.readValue(line, type)).toList();
    }

    private static String read(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
