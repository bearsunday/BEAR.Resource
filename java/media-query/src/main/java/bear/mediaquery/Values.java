package bear.mediaquery;

import java.sql.Blob;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Locale;
import org.jspecify.annotations.Nullable;
import org.springframework.util.ClassUtils;
import org.springframework.util.NumberUtils;

/** Java values as the database keeps them: a time in UTC, an enum as its name in lower case, a boolean as 1 or 0. */
final class Values {
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private Values() {
    }

    static @Nullable Object toDb(@Nullable Object value) {
        return switch (value) {
            case Instant time -> DATETIME.format(time.atOffset(ZoneOffset.UTC));
            case LocalDate date -> date.toString();
            case Enum<?> constant -> constant.name().toLowerCase(Locale.ROOT);
            case Boolean flag -> flag ? 1 : 0;
            case Collection<?> list -> list.stream().map(Values::toDb).toList();
            case null, default -> value;
        };
    }

    /** @param where names the value in the message of a value that does not fit */
    static @Nullable Object fromDb(@Nullable Object value, Class<?> type, String where) {
        if (value == null) {
            if (type.isPrimitive()) {
                throw new IllegalStateException(where + " is NULL, which a " + type + " cannot be");
            }

            return null;
        }

        var target = ClassUtils.resolvePrimitiveIfNecessary(type);
        try {
            return target.isInstance(value) ? value : convert(value, target);
        } catch (IllegalArgumentException | java.time.DateTimeException | SQLException e) {
            throw new IllegalStateException(where + " is not a " + type.getSimpleName() + ": " + value, e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Object convert(Object value, Class<?> type) throws SQLException {
        if (value instanceof Blob blob && type == byte[].class) {
            return blob.getBytes(1, Math.toIntExact(blob.length()));
        }

        if (type == String.class) {
            return value.toString();
        }

        if (type == Instant.class) {
            return instant(value);
        }

        if (type == LocalDate.class) {
            return value instanceof java.sql.Date date ? date.toLocalDate() : LocalDate.parse(value.toString());
        }

        if (type == Boolean.class) {
            return bool(value);
        }

        if (type.isEnum()) {
            for (var constant : type.getEnumConstants()) {
                if (((Enum<?>) constant).name().equalsIgnoreCase(value.toString())) {
                    return constant;
                }
            }
        } else if (Number.class.isAssignableFrom(type)) {
            var number = (Class<? extends Number>) type;

            return value instanceof Number from
                    ? NumberUtils.convertNumberToTargetClass(from, number)
                    : NumberUtils.parseNumber(value.toString(), number);
        }

        throw new IllegalArgumentException("A " + value.getClass().getName() + " does not become a " + type.getName());
    }

    /** A DATETIME has no zone and is in UTC. */
    private static Instant instant(Object value) {
        return switch (value) {
            case Timestamp timestamp -> timestamp.toLocalDateTime().toInstant(ZoneOffset.UTC);
            case LocalDateTime time -> time.toInstant(ZoneOffset.UTC);
            default -> {
                var text = value.toString().replace(' ', 'T');

                yield text.matches(".*T.*(Z|[+-]\\d\\d:?\\d\\d)")
                        ? DateTimeFormatter.ISO_OFFSET_DATE_TIME.parse(text, Instant::from)
                        : LocalDateTime.parse(text).toInstant(ZoneOffset.UTC);
            }
        };
    }

    private static boolean bool(Object value) {
        return switch (value.toString().toLowerCase(Locale.ROOT)) {
            case "1", "true" -> true;
            case "0", "false" -> false;
            default -> throw new IllegalArgumentException("Not 1 or 0");
        };
    }
}
