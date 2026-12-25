package bear.resource.spring;

import bear.resource.InputError;
import bear.resource.Method;
import bear.resource.ResourceException;
import bear.resource.ResourceRegistry;
import bear.resource.ResourceUri;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Path;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.AnnotatedParameterizedType;
import java.lang.reflect.AnnotatedType;
import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jspecify.annotations.Nullable;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.StaticMethodMatcherPointcut;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.AnnotatedElementUtils;

/**
 * Refuses an input that breaks what {@code @Valid} or a constraint of Bean Validation says of it, with an error for each
 * field, as an input that breaks its JSON Schema.
 */
final class ValidInput implements MethodInterceptor {
    private final ObjectProvider<Validator> validator;

    private ValidInput(ObjectProvider<Validator> validator) {
        this.validator = validator;
    }

    static Advisor advisor(ObjectProvider<Validator> validator) {
        var advisor = new DefaultPointcutAdvisor(new Handlers(), new ValidInput(validator));
        // Before a transaction begins, whose order is the last
        advisor.setOrder(Ordered.LOWEST_PRECEDENCE - 1);

        return advisor;
    }

    /** What says that it checks, and does not, is worse than nothing. */
    static void requireValidator(ResourceRegistry registry, ObjectProvider<Validator> validator) {
        var validated = registry.entries().stream()
                .flatMap(entry -> entry.handlers().entrySet().stream().filter(handler -> isValidated(handler.getValue()))
                        .map(handler -> handler.getKey() + " " + entry.uri())).toList();
        if (!validated.isEmpty() && validator.stream().findAny().isEmpty()) {
            throw new IllegalStateException("%s have a parameter with @Valid or a constraint, and nothing checks it: add spring-boot-starter-validation"
                    .formatted(String.join(", ", validated)));
        }
    }

    private static final class Handlers extends StaticMethodMatcherPointcut {
        @Override
        public boolean matches(java.lang.reflect.Method method, Class<?> targetClass) {
            return method.getDeclaringClass().isAnnotationPresent(ResourceUri.class)
                    && Arrays.stream(Method.values()).anyMatch(value -> value.handlerName().equals(method.getName()))
                    && isValidated(method);
        }
    }

    private static boolean isValidated(java.lang.reflect.Method handler) {
        return Arrays.stream(handler.getParameters()).anyMatch(parameter -> hasConstraint(parameter) || holdsValidated(parameter.getAnnotatedType()));
    }

    /** Whether what it holds has a constraint, as in {@code List<@NotBlank String>}. */
    private static boolean holdsValidated(AnnotatedType type) {
        return type instanceof AnnotatedParameterizedType generic
                && Arrays.stream(generic.getAnnotatedActualTypeArguments()).anyMatch(held -> hasConstraint(held) || holdsValidated(held));
    }

    private static boolean hasConstraint(AnnotatedElement element) {
        return element.isAnnotationPresent(Valid.class) || AnnotatedElementUtils.hasMetaAnnotationTypes(element, Constraint.class);
    }

    @Override
    public @Nullable Object invoke(MethodInvocation invocation) throws Throwable {
        var handler = invocation.getMethod();
        var target = invocation.getThis();
        var errors = validator.getObject().forExecutables().validateParameters(target, handler, invocation.getArguments()).stream()
                .map(violation -> error(handler, violation))
                .sorted(Comparator.comparing(InputError::field).thenComparing(InputError::type)).toList();
        if (!errors.isEmpty()) {
            throw ResourceException.input(handler.getDeclaringClass(),
                    errors.stream().map(error -> error.field() + " " + error.message()).collect(Collectors.joining(", ")), errors, null);
        }

        return invocation.proceed();
    }

    private static InputError error(java.lang.reflect.Method handler, ConstraintViolation<?> violation) {
        var type = violation.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName();

        return new InputError(field(handler, violation.getPropertyPath()), type, violation.getMessage());
    }

    /** As a request names it: the components of a record are parameters, and an item of a list is {@code guests.0.name}. */
    private static String field(java.lang.reflect.Method handler, Path path) {
        var ofRecord = Arrays.stream(handler.getParameters()).filter(parameter -> parameter.getType().isRecord())
                .map(java.lang.reflect.Parameter::getName).collect(Collectors.toSet());
        var nodes = StreamSupport.stream(path.spliterator(), false).toList();
        var parameter = nodes.get(1).getName();

        return nodes.stream().skip(ofRecord.contains(parameter) ? 2 : 1)
                .map(Path.Node::toString).collect(Collectors.joining(".")).replaceAll("\\.<[^>]*>", "").replaceAll("\\[(\\w+)]", ".$1");
    }
}
