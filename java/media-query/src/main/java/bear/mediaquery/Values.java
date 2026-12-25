package bear.mediaquery;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.support.JdbcUtils;
import org.springframework.util.ClassUtils;
import org.springframework.util.NumberUtils;

/** Java values as the database keeps them: an {@link Instant} in UTC, a {@link LocalDateTime} as it is, an enum as its name in lower case, a boolean as 1 or 0. */
final class Values {
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATETIME_WITH_FRACTION = new DateTimeFormatterBuilder()
            .append(DateTimeFormatter.ISO_LOCAL_DATE).appendLiteral(' ').append(DateTimeFormatter.ISO_LOCAL_TIME).toFormatter(Locale.ROOT);

    private static final Set<Class<?>> INTEGERS = Set.of(Byte.class, Short.class, Integer.class, Long.class, BigInteger.class);

    private Values() {
    }

    static @Nullable Object toDb(@Nullable Object value) {
        return switch (value) {
            case Instant time -> DATETIME.format(time.atOffset(ZoneOffset.UTC));
            case LocalDateTime time -> DATETIME.format(time);
            case LocalDate date -> date.toString();
            case Enum<?> constant -> constant.name().toLowerCase(Locale.ROOT);
            case Boolean flag -> flag ? 1 : 0;
            case Collection<?> list -> list.stream().map(Values::toDb).toList();
            case null, default -> value;
        };
    }

    /** @param where names the value in the message of a value that does not fit */
    static @Nullable Object read(ResultSet row, int column, Class<?> type, String where) throws SQLException {
        var value = JdbcUtils.getResultSetValue(row, column);
        if (value instanceof Timestamp) {
            // A Timestamp is in the zone of the JVM, where the time of the column may not exist
            value = row.getObject(column, LocalDateTime.class);
        }

        if (value == null) {
            if (type.isPrimitive()) {
                throw new IllegalStateException(where + " is NULL, which a " + type + " cannot be");
            }

            return null;
        }

        var target = ClassUtils.resolvePrimitiveIfNecessary(type);
        try {
            return target.isInstance(value) ? value : convert(value, target);
        } catch (IllegalArgumentException | ArithmeticException | DateTimeException e) {
            throw new IllegalStateException(where + " is not a " + type.getSimpleName() + ": " + value, e);
        }
    }

    @SuppressWarnings("unchecked")
    private static Object convert(Object value, Class<?> type) {
        if (value instanceof byte[]) {
            throw new IllegalArgumentException("It is binary");
        }

        if (type == String.class) {
            return value instanceof LocalDateTime time ? DATETIME_WITH_FRACTION.format(time) : value.toString();
        }

        if (type == Instant.class) {
            return instant(value);
        }

        if (type == LocalDateTime.class) {
            // Text with a zone is refused, because the zone would be lost
            return LocalDateTime.parse(value.toString().replace(' ', 'T'));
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
            var number = new BigDecimal(value.toString().strip());

            return NumberUtils.convertNumberToTargetClass(
                    INTEGERS.contains(type) ? number.toBigIntegerExact() : number, (Class<? extends Number>) type);
        }

        throw new IllegalArgumentException("A " + value.getClass().getName() + " does not become a " + type.getName());
    }

    /** A DATETIME has no zone and is in UTC. */
    private static Instant instant(Object value) {
        return switch (value) {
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
