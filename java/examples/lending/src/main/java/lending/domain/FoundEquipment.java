package lending.domain;

import org.jspecify.annotations.Nullable;

/** @param taken on a day of the period that was searched for */
public record FoundEquipment(String equipmentId, String name, Category category, @Nullable String trouble, boolean taken) {
    public Availability availability() {
        return Availability.of(trouble, taken);
    }
}
