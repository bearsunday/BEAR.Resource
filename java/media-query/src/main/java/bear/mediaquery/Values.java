package bear.mediaquery;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Locale;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.jdbc.core.SqlTypeValue;
import org.springframework.jdbc.core.StatementCreatorUtils;
import org.springframework.jdbc.support.JdbcUtils;
import org.springframework.util.ClassUtils;
import org.springframework.util.NumberUtils;

/** Java values as the database keeps them: an {@link Instant} in UTC, a {@link LocalDateTime} as it is, and an enum as its name in lower case. */
final class Values {
    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter DATETIME_WITH_FRACTION = new DateTimeFormatterBuilder()
            .append(DateTimeFormatter.ISO_LOCAL_DATE).appendLiteral(' ').append(DateTimeFormatter.ISO_LOCAL_TIME).toFormatter(Locale.ROOT);

    private static final Set<Class<?>> INTEGERS = Set.of(Byte.class, Short.class, Integer.class, Long.class, BigInteger.class);

    private Values() {
    }

    /** @param type what the parameter is declared as, which a NULL needs, because PostgreSQL asks what it is a NULL of */
    static @Nullable Object toDb(@Nullable Object value, Class<?> type) {
        return switch (value) {
            case null -> new SqlParameterValue(nullType(type), null);
            case Instant time -> new Moment(time);
            case LocalDateTime time -> new TextOf(DATETIME.format(time), time.truncatedTo(ChronoUnit.SECONDS));
            case LocalDate date -> new TextOf(date.toString(), date);
            case Enum<?> constant -> constant.name().toLowerCase(Locale.ROOT);
            case Collection<?> list -> list.stream().map(item -> toDb(item, Object.class)).toList();
            default -> value;
        };
    }

    private static int nullType(Class<?> type) {
        // Its driver gives a time that is there no type, so a NULL has none either: a query works with both or with neither
        return type == Instant.class || type == LocalDateTime.class ? Types.NULL
                : type.isEnum() ? Types.VARCHAR
                : StatementCreatorUtils.javaTypeToSqlParameterType(type);
    }

    /** A date or a time as text, except for PostgreSQL, which does not take text for one. */
    private record TextOf(String text, Object value) implements SqlTypeValue {
        @Override
        public void setTypeValue(PreparedStatement statement, int index, int sqlType, @Nullable String typeName) throws SQLException {
            if (product(statement).equals("PostgreSQL")) {
                statement.setObject(index, value);
            } else {
                statement.setString(index, text);
            }
        }
    }

    /**
     * An instant for a column that has a zone or has none and is in UTC, whatever the zone of the session is.
     *
     * <p>PostgreSQL reads text without a type as what the column is, and then ignores the offset if the column has no zone.
     */
    private record Moment(Instant time) implements SqlTypeValue {
        @Override
        public void setTypeValue(PreparedStatement statement, int index, int sqlType, @Nullable String typeName) throws SQLException {
            var utc = time.atOffset(ZoneOffset.UTC).truncatedTo(ChronoUnit.SECONDS);
            var product = product(statement);
            if (product.equals("PostgreSQL")) {
                statement.setObject(index, DATETIME.format(utc) + "+00:00", Types.OTHER);
            } else if (product.equals("H2") && statement.getParameterMetaData().getParameterType(index) == Types.TIMESTAMP_WITH_TIMEZONE) {
                statement.setObject(index, utc);
            } else {
                statement.setString(index, DATETIME.format(utc));
            }
        }
    }

    private static String product(PreparedStatement statement) throws SQLException {
        return statement.getConnection().getMetaData().getDatabaseProductName();
    }

    /** @param where names the value in the message of a value that does not fit */
    static @Nullable Object read(ResultSet row, int column, Class<?> type, String where) throws SQLException {
        var value = JdbcUtils.getResultSetValue(row, column);
        if (value instanceof Timestamp) {
            // A Timestamp is in the zone of the JVM, where the time of the column may not exist
            var hasZone = row.getMetaData().getColumnTypeName(column).equalsIgnoreCase("timestamptz");
            value = hasZone ? row.getObject(column, OffsetDateTime.class) : row.getObject(column, LocalDateTime.class);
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
