package lending.domain;

import static java.util.Comparator.comparing;

import bear.mediaquery.Pages;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
class FakeEquipments implements EquipmentQuery, EquipmentCommand {
    private final FakeTables tables;

    FakeEquipments(FakeTables tables) {
        this.tables = tables;
    }

    @Override
    public Optional<Equipment> item(String equipmentId) {
        return Optional.ofNullable(tables.equipments.get(equipmentId));
    }

    @Override
    public Pages<FoundEquipment> search(
            @Nullable String keyword, @Nullable Category category, LocalDate startOn, LocalDate endOn, boolean free, LocalDate today) {
        return Pages.of(tables.equipments.values().stream()
                .filter(row -> keyword == null || lower(row.name() + ' ' + row.note()).contains(lower(keyword)))
                .filter(row -> category == null || row.category() == category)
                .map(row -> new FoundEquipment(
                        row.equipmentId(), row.name(), row.category(), row.trouble(),
                        tables.joined().anyMatch(loan -> loan.equipmentId().equals(row.equipmentId()) && loan.takes(startOn, endOn, today))))
                .filter(row -> !free || row.availability() == Availability.FREE)
                .sorted(comparing(FoundEquipment::name).thenComparing(FoundEquipment::equipmentId))
                .toList(), 8);
    }

    @Override
    public int trouble(String equipmentId, @Nullable String trouble) {
        var row = tables.equipments.get(equipmentId);
        if (row == null) {
            return 0;
        }

        tables.equipments.put(equipmentId, new Equipment(equipmentId, row.name(), row.category(), row.note(), row.maxDays(), trouble));

        return 1;
    }

    private static String lower(String text) {
        return text.toLowerCase(Locale.ROOT);
    }
}
