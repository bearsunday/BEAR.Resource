package lending.view;

import bear.resource.ParameterConverter;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.core.convert.TypeDescriptor;

/**
 * As the starter converts, but a date or a kind that a search form sends empty, and that may be left out, is left out. A
 * browser sends every field of a form.
 */
@Configuration
class FormValues {
    @Bean
    ParameterConverter parameterConverter() {
        var conversion = new ApplicationConversionService();

        return (value, parameter) -> {
            var converted = conversion.convert(value, new TypeDescriptor(MethodParameter.forParameter(parameter)));
            if (converted == null && !parameter.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
                throw new IllegalArgumentException("'" + value + "' is empty");
            }

            return converted;
        };
    }
}
