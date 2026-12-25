package bear.resource.spring;

import bear.resource.LinkException;
import bear.resource.ParameterConverter;
import bear.resource.ResourceRegistry;
import bear.resource.UploadedFile;
import java.lang.reflect.Executable;
import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.security.Principal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.util.ClassUtils;

/**
 * Refuses the parameters that Spring MVC would fill, and a resource does not: every parameter is an input here, and the
 * user or a header would be whatever the request says it is.
 */
final class InputTypes {
    /** By their names: an application may have no Spring Security. */
    private static final String SECURITY = "org.springframework.security.";

    /** The annotations of these say where a value is from, or how it is named. None of them is read. */
    private static final List<String> NOT_READ = List.of(
            "org.springframework.web.bind.annotation.", "org.springframework.beans.factory.annotation.", "org.springframework.validation.annotation.");

    private static final String USER = "no request may say who the user is. Take a bean in the constructor instead, "
            + "such as an interface CurrentUser { User get(); } of your own, whose bean reads the SecurityContextHolder";

    private static final String NOT_AN_INPUT = "A request fills a parameter by its own name, from the query, a form or a JSON object; "
            + "@Nullable and @Default say what may be left out. What is no input, such as a header, is from a bean in the constructor";

    private InputTypes() {
    }

    static void verify(ResourceRegistry registry, ParameterConverter converter) {
        var broken = new ArrayList<String>();
        for (var entry : registry.entries()) {
            entry.handlers().forEach((method, handler) -> {
                for (var reason : reasons(handler, converter)) {
                    broken.add("%s %s: %s".formatted(method, entry.uri(), reason));
                }
            });
        }

        if (!broken.isEmpty()) {
            throw new LinkException("Parameters that are no input:\n  " + String.join("\n  ", broken));
        }
    }

    private static List<String> reasons(Executable handler, ParameterConverter converter) {
        var reasons = new ArrayList<String>();
        for (var parameter : handler.getParameters()) {
            var type = parameter.getType();
            var reason = reason(parameter, converter);
            if (reason != null) {
                reasons.add(parameter.getName() + " " + reason);
            } else if (type.isRecord() && type != UploadedFile.class) {
                reasons.addAll(reasons(constructor(type), converter));
            }
        }

        return reasons;
    }

    private static @Nullable String reason(Parameter parameter, ParameterConverter converter) {
        var type = parameter.getType();
        for (var annotation : MergedAnnotations.from(parameter).stream().map(MergedAnnotation::getType).toList()) {
            var name = '@' + annotation.getSimpleName();
            if (annotation.getName().startsWith(SECURITY)) {
                return "has " + name + ": " + USER;
            }

            if (NOT_READ.stream().anyMatch(annotation.getName()::startsWith)) {
                return "has " + name + ", which is not read here. " + (name.equals("@Validated") ? "Write @Valid" : NOT_AN_INPUT);
            }
        }

        if (isUser(type)) {
            return "is a " + type.getSimpleName() + (Principal.class.isAssignableFrom(type) ? ", which is a Principal: " : ": ") + USER;
        }

        return type.isRecord() || type == List.class || type == UploadedFile.class
                || !(converter instanceof TextConverter own) || own.canConvert(type, parameter)
                ? null : "is a " + type.getSimpleName() + ", which no text becomes. " + NOT_AN_INPUT;
    }

    private static boolean isUser(Class<?> type) {
        return Principal.class.isAssignableFrom(type) || type.getName().startsWith(SECURITY)
                || Arrays.stream(ClassUtils.getAllInterfacesForClass(type)).anyMatch(own -> own.getName().startsWith(SECURITY));
    }

    private static Executable constructor(Class<?> type) {
        try {
            return type.getDeclaredConstructor(
                    Arrays.stream(type.getRecordComponents()).map(RecordComponent::getType).toArray(Class<?>[]::new));
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }
}
