package lending.domain;

import org.jspecify.annotations.Nullable;

/** @param trouble what is broken, or null while it can be used */
public record Equipment(String equipmentId, String name, Category category, String note, int maxDays, @Nullable String trouble) {
}
