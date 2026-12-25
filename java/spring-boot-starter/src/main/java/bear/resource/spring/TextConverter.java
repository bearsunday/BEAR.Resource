package bear.resource.spring;

import bear.resource.ParameterConverter;
import java.lang.reflect.AnnotatedElement;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.core.ResolvableType;
import org.springframework.core.convert.ConversionService;
import org.springframework.core.convert.TypeDescriptor;

/** The conversion of Spring Boot, which takes the name of an enum in any case: it is the same text in a URI and in JSON. */
final class TextConverter implements ParameterConverter {
    private static final TypeDescriptor TEXT = TypeDescriptor.valueOf(String.class);

    private final ConversionService conversion = new ApplicationConversionService();

    @Override
    public Object convert(String value, Class<?> type, AnnotatedElement parameter) {
        var converted = conversion.convert(value, target(type, parameter));
        if (converted == null) {
            throw new IllegalArgumentException("'" + value + "' is empty");
        }

        return converted;
    }

    /** Whether there is any text that becomes one. */
    boolean canConvert(Class<?> type, AnnotatedElement parameter) {
        return conversion.canConvert(TEXT, target(type, parameter));
    }

    private static TypeDescriptor target(Class<?> type, AnnotatedElement parameter) {
        return new TypeDescriptor(ResolvableType.forClass(type), type, parameter.getAnnotations());
    }
}
