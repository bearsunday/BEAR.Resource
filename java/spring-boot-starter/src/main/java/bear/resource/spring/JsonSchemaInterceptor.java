package bear.resource.spring;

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
import com.networknt.schema.dialect.Dialect;
import com.networknt.schema.dialect.Dialects;
import com.networknt.schema.keyword.NonValidationKeyword;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.util.function.SingletonSupplier;
import tools.jackson.databind.json.JsonMapper;

/** Validates the parameters and the body of the methods that declare a {@link JsonSchema}. */
final class JsonSchemaInterceptor implements MethodInterceptor {
    /** That of a schema without a $schema first. None of them knows errorMessage, and each would warn of it. */
    private static final List<Dialect> DIALECTS = Stream.of(Dialects.getDraft202012(), Dialects.getDraft201909(), Dialects.getDraft7(), Dialects.getDraft6(), Dialects.getDraft4())
            .map(dialect -> Dialect.builder(dialect).keyword(new NonValidationKeyword("errorMessage")).build()).toList();

    private final SchemaRegistry registry = SchemaRegistry.withDialects(DIALECTS, options -> options.defaultDialectId(DIALECTS.getFirst().getId()));
    private final SchemaSentences sentences = new SchemaSentences(registry);
    private final Map<String, Schema> schemas = new ConcurrentHashMap<>();
    private final String bodyDir;
    private final String paramsDir;
    private final ObjectProvider<JsonMapper> json;
    private final SingletonSupplier<JsonMapper> requests;

    JsonSchemaInterceptor(String bodyDir, String paramsDir, ObjectProvider<JsonMapper> json) {
        this.bodyDir = bodyDir;
        this.paramsDir = paramsDir;
        this.json = json;
        this.requests = SingletonSupplier.of(() -> RequestNames.of(json.getObject()));
    }

    @Override
    public @Nullable Object invoke(MethodInvocation invocation) throws Throwable {
        var schema = invocation.getMethod().getAnnotation(JsonSchema.class);
        if (!schema.params().isEmpty()) {
            var errors = validate(paramsDir + schema.params(), parameters(invocation), requests.obtain());
            if (!errors.isEmpty()) {
                throw refusal(invocation.getMethod().getDeclaringClass(), schema(paramsDir + schema.params()), errors);
            }
        }

        var result = invocation.proceed();
        if (!schema.value().isEmpty() && result instanceof Resource<?> resource && !resource.isError() && resource.body() != null) {
            var errors = validate(bodyDir + schema.value(), resource.body(), json.getObject());
            if (!errors.isEmpty()) {
                throw new ResourceException(500, invocation.getMethod() + " breaks " + schema.value() + ": " + message(errors));
            }
        }

        return result;
    }

    private Schema schema(String location) {
        return schemas.computeIfAbsent(location, path -> registry.getSchema(SchemaLocation.of("classpath:" + path)));
    }

    private List<Error> validate(String location, Object value, JsonMapper json) {
        return schema(location).validate(json.writeValueAsString(value), InputFormat.JSON,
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

            if (invocation.getArguments()[i] instanceof Record input) {
                requests.obtain().convertValue(input, Map.class).forEach((name, value) -> values.put(String.valueOf(name), value));
            } else {
                values.put(parameters[i].getName(), invocation.getArguments()[i]);
            }
        }

        return values;
    }

    private ResourceException refusal(Class<?> resource, Schema schema, List<Error> errors) {
        var inputErrors = new ArrayList<InputError>();
        var said = new ArrayList<InputError>();
        for (var error : errors) {
            // "required" is about the object that lacks the property, and names the property apart
            var field = (error.getInstanceLocation() + (error.getProperty() == null ? "" : "/" + error.getProperty()))
                    .replaceFirst("^/+", "").replace('/', '.');
            var sentence = sentences.of(schema, error);
            var inputError = new InputError(field, error.getKeyword(), sentence == null ? error.getMessage() : sentence);
            inputErrors.add(inputError);
            if (sentence != null) {
                said.add(inputError);
            }
        }

        var message = message(errors);

        return ResourceException.input(resource, message, inputErrors, new SchemaRefusal(message, said));
    }

    private static String message(List<Error> errors) {
        return errors.stream().map(error -> error.getInstanceLocation() + " " + error.getMessage()).collect(Collectors.joining(", "));
    }
}
