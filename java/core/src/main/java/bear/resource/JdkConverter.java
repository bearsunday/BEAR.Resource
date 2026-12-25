package bear.resource;

import java.lang.reflect.Parameter;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;

/**
 * Knows the value types of the JDK, each as its own {@code toString()} writes it: numbers, {@code true} and {@code false},
 * enums in any case, ISO 8601 dates and times, UUID. For a type of your own, write a {@link ParameterConverter} that asks
 * this one for the rest.
 */
public final class JdkConverter implements ParameterConverter {
    private static final Map<Class<?>, Function<String, Object>> TYPES = Map.ofEntries(
            Map.entry(String.class, value -> value),
            Map.entry(boolean.class, JdkConverter::bool),
            Map.entry(Boolean.class, JdkConverter::bool),
            Map.entry(char.class, JdkConverter::character),
            Map.entry(Character.class, JdkConverter::character),
            Map.entry(byte.class, Byte::valueOf),
            Map.entry(Byte.class, Byte::valueOf),
            Map.entry(short.class, Short::valueOf),
            Map.entry(Short.class, Short::valueOf),
            Map.entry(int.class, Integer::valueOf),
            Map.entry(Integer.class, Integer::valueOf),
            Map.entry(long.class, Long::valueOf),
            Map.entry(Long.class, Long::valueOf),
            Map.entry(float.class, Float::valueOf),
            Map.entry(Float.class, Float::valueOf),
            Map.entry(double.class, Double::valueOf),
            Map.entry(Double.class, Double::valueOf),
            Map.entry(BigInteger.class, BigInteger::new),
            Map.entry(BigDecimal.class, BigDecimal::new),
            Map.entry(UUID.class, UUID::fromString),
            Map.entry(Instant.class, Instant::parse),
            Map.entry(LocalDate.class, LocalDate::parse),
            Map.entry(LocalTime.class, LocalTime::parse),
            Map.entry(LocalDateTime.class, LocalDateTime::parse),
            Map.entry(OffsetDateTime.class, OffsetDateTime::parse),
            Map.entry(ZonedDateTime.class, ZonedDateTime::parse),
            Map.entry(Year.class, Year::parse),
            Map.entry(YearMonth.class, YearMonth::parse),
            Map.entry(Duration.class, Duration::parse),
            Map.entry(ZoneId.class, ZoneId::of));

    @Override
    public Object convert(String value, Parameter parameter) {
        var type = parameter.getType();
        if (type.isEnum()) {
            return constant(value, type);
        }

        var parse = TYPES.get(type);
        if (parse == null) {
            throw new IllegalArgumentException("JdkConverter does not know " + type.getName() + "; give the client a ParameterConverter that does");
        }

        return parse.apply(value);
    }

    private static Object constant(String value, Class<?> type) {
        // Two constants may differ in case only, so the exact name comes first
        return Arrays.stream(type.getEnumConstants())
                .filter(constant -> ((Enum<?>) constant).name().equalsIgnoreCase(value))
                .min(Comparator.comparing(constant -> !((Enum<?>) constant).name().equals(value)))
                .orElseThrow(() -> new IllegalArgumentException("'" + value + "' is not a " + type.getSimpleName()));
    }

    private static Object bool(String value) {
        return switch (value) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException("'" + value + "' is not true or false");
        };
    }

    private static Object character(String value) {
        if (value.length() != 1) {
            throw new IllegalArgumentException("'" + value + "' is not one character");
        }

        return value.charAt(0);
    }
}
