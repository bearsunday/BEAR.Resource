package bear.resource.spring;

import bear.resource.BodyTree;
import bear.resource.InputError;
import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceException;
import bear.resource.UploadedFile;
import com.networknt.schema.Error;
import com.networknt.schema.InputFormat;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.json.JsonMapper;

/** Validates the parameters and the body of the methods that declare a {@link JsonSchema}. */
final class JsonSchemaInterceptor implements MethodInterceptor {
    private final SchemaRegistry registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
    private final Map<String, Schema> schemas = new ConcurrentHashMap<>();
    private final String bodyDir;
    private final String paramsDir;
    private final ObjectProvider<JsonMapper> json;
    private final ObjectProvider<BodyTree> trees;

    JsonSchemaInterceptor(String bodyDir, String paramsDir, ObjectProvider<JsonMapper> json, ObjectProvider<BodyTree> trees) {
        this.bodyDir = bodyDir;
        this.paramsDir = paramsDir;
        this.json = json;
        this.trees = trees;
    }

    @Override
    public @Nullable Object invoke(MethodInvocation invocation) throws Throwable {
        var schema = invocation.getMethod().getAnnotation(JsonSchema.class);
        if (!schema.params().isEmpty()) {
            var errors = validate(paramsDir + schema.params(), parameters(invocation));
            if (!errors.isEmpty()) {
                throw ResourceException.input(
                        invocation.getMethod().getDeclaringClass(), message(errors),
                        errors.stream().map(JsonSchemaInterceptor::inputError).toList(), null);
            }
        }

        var result = invocation.proceed();
        if (!schema.value().isEmpty() && result instanceof Resource<?> resource && !resource.isError() && resource.body() != null) {
            var errors = validate(bodyDir + schema.value(), resource.body());
            if (!errors.isEmpty()) {
                throw new ResourceException(500, invocation.getMethod() + " breaks " + schema.value() + ": " + message(errors));
            }
        }

        return result;
    }

    private List<Error> validate(String location, Object value) {
        var schema = schemas.computeIfAbsent(location, path -> registry.getSchema(SchemaLocation.of("classpath:" + path)));

        return schema.validate(json.getObject().writeValueAsString(value), InputFormat.JSON,
                context -> context.executionConfig(config -> config.formatAssertionsEnabled(true)));
    }

    private Map<String, @Nullable Object> parameters(MethodInvocation invocation) {
        var parameters = invocation.getMethod().getParameters();
        var values = new LinkedHashMap<String, @Nullable Object>();
        for (var i = 0; i < parameters.length; i++) {
            // A file is not JSON; the resource looks at it
            if (parameters[i].getType() == UploadedFile.class) {
                continue;
            }

            if (invocation.getArguments()[i] instanceof Record input && trees.getObject().of(input) instanceof Map<?, ?> fields) {
                fields.forEach((name, value) -> values.put(String.valueOf(name), value));
            } else {
                values.put(parameters[i].getName(), invocation.getArguments()[i]);
            }
        }

        return values;
    }

    private static InputError inputError(Error error) {
        // "required" is about the object that lacks the property, and names the property apart
        var field = error.getInstanceLocation() + (error.getProperty() == null ? "" : "/" + error.getProperty());

        return new InputError(field.replaceFirst("^/+", "").replace('/', '.'), error.getKeyword(), error.getMessage());
    }

    private static String message(List<Error> errors) {
        return errors.stream().map(error -> error.getInstanceLocation() + " " + error.getMessage()).collect(Collectors.joining(", "));
    }
}
