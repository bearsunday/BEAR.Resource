package bear.resource.openapi;

import bear.resource.AppUri;
import bear.resource.Default;
import bear.resource.Download;
import bear.resource.Embed;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.LinkTemplate;
import bear.resource.Method;
import bear.resource.ParameterConverter;
import bear.resource.ResourceRegistry;
import bear.resource.ResourceRegistry.Entry;
import bear.resource.UploadedFile;
import java.lang.reflect.Constructor;
import java.lang.reflect.Parameter;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.core.ResolvableType;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.util.ClassUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * The app resources as OpenAPI 3.1.
 *
 * <p>It says what the declarations say and no more. The code a method answers with is not declared, so a success is
 * {@code 2XX} and a refusal is {@code default}, until a story has seen the code.
 */
final class OpenApiDocument {
    private static final String HAL = "application/hal+json";
    private static final String HAL_LINK = "HalLink";
    private static final String REFUSAL = "Refusal";
    /** What a schema can say without speaking of two parameters at once. */
    private static final Set<String> SEPARATE = Set.of(
            "$schema", "$id", "$comment", "$defs", "title", "description", "examples", "type", "properties", "required", "additionalProperties");

    private final ResourceRegistry registry;
    private final SchemaFiles schemas;
    private final String bodyDir;
    private final String paramsDir;
    private final ParameterConverter converter;
    private final JsonMapper json;
    private StoryCodes codes = new StoryCodes();

    OpenApiDocument(
            ResourceRegistry registry, SchemaFiles schemas, String bodyDir, String paramsDir, ParameterConverter converter, JsonMapper json) {
        this.registry = registry;
        this.schemas = schemas;
        this.bodyDir = bodyDir;
        this.paramsDir = paramsDir;
        this.converter = converter;
        this.json = json;
        schemas.name(HAL_LINK, HAL_LINK);
        schemas.name(REFUSAL, REFUSAL);
    }

    /** An operation: a method of a resource. */
    private record Operation(Entry entry, Method method) {
        String path() {
            return AppUri.parse(entry.uri()).path();
        }

        JsonSchema schema() {
            return entry.handler(method).getAnnotation(JsonSchema.class);
        }

        /** The {@code T} of the {@code Resource<T>} it returns. */
        Type body() {
            return entry.handler(method).getGenericReturnType() instanceof ParameterizedType type ? type.getActualTypeArguments()[0] : Object.class;
        }
    }

    /** A link and the operation it follows. */
    private record Leading(Link link, Operation from) {
    }

    /**
     * @param place the path the resources are below, with the context path; empty at the root
     * @param seen what the stories saw
     */
    ObjectNode of(String title, String version, String place, StoryCodes seen) {
        codes = seen;
        var document = json.createObjectNode().put("openapi", "3.1.0");
        document.putObject("info").put("title", title).put("version", version);
        document.putArray("servers").addObject().put("url", place.isEmpty() ? "/" : place);
        var paths = document.putObject("paths");
        for (var entry : registry.entries()) {
            if (isServed(entry.uri())) {
                var path = paths.putObject(AppUri.parse(entry.uri()).path());
                for (var method : entry.handlers().keySet()) {
                    describe(path.putObject(method.name().toLowerCase(Locale.ROOT)), new Operation(entry, method));
                }
            }
        }

        var components = document.putObject("components").putObject("schemas");
        components.set(HAL_LINK, json.readTree("""
                {"type": "object", "required": ["href"], "properties": {
                  "href": {"type": "string"},
                  "templated": {"type": "boolean", "description": "The href is a URI template; the client gives the names in it"},
                  "method": {"type": "string", "description": "The method to follow it with, in lower case. GET when it is not there"}}}"""));
        components.set(REFUSAL, json.readTree("""
                {"type": "object", "properties": {
                  "message": {"type": "string"},
                  "errors": {"type": "array", "description": "What is wrong with each field", "items": {
                    "type": "object", "required": ["field", "type", "message"], "properties": {
                      "field": {"type": "string", "description": "Empty for the input as a whole"},
                      "type": {"type": "string", "description": "required, type, invalid, or the JSON Schema keyword it breaks"},
                      "message": {"type": "string"}}}}}}"""));
        schemas.components().forEach(components::set);

        return document;
    }

    private static boolean isServed(String uri) {
        return uri.startsWith("app://");
    }

    /** A name as OpenAPI allows one. */
    static String plain(String name) {
        return name.replaceAll("[^A-Za-z0-9._-]", "_");
    }

    /** {@code putTodoComplete} for PUT of {@code /todo-complete}. */
    private String id(Operation operation) {
        var words = operation.path().split("[^A-Za-z0-9]+");
        var wanted = operation.method().name().toLowerCase(Locale.ROOT) + Arrays.stream(words)
                .filter(word -> !word.isEmpty()).map(word -> Character.toUpperCase(word.charAt(0)) + word.substring(1)).collect(Collectors.joining());

        return schemas.name(operation.method() + " " + operation.entry().uri(), wanted);
    }

    private void describe(ObjectNode node, Operation operation) {
        node.put("operationId", id(operation));
        var description = new LinkedHashSet<String>(leading(operation));
        describeInput(node, operation, description);
        if (!description.isEmpty()) {
            node.put("description", String.join("\n\n", description));
        }

        describeAnswers(node.putObject("responses"), operation);
    }

    /** Every link to the operation, by the rel. */
    private List<String> leading(Operation operation) {
        var from = new LinkedHashMap<String, Set<String>>();
        links(operation).forEach(link -> from.computeIfAbsent(link.link().rel(), rel -> new TreeSet<>()).add('`' + link.from().path() + '`'));

        return from.entrySet().stream().map(rel -> "Followed as `" + rel.getKey() + "` from " + String.join(", ", rel.getValue()) + ".").toList();
    }

    private List<Leading> links(Operation target) {
        var links = new ArrayList<Leading>();
        for (var entry : registry.entries()) {
            for (var method : entry.handlers().keySet()) {
                for (var link : isServed(entry.uri()) ? entry.links(method) : List.<Link>of()) {
                    if (link.method() == target.method() && LinkTemplate.parse(link.href()).base().equals(target.entry().uri())) {
                        links.add(new Leading(link, new Operation(entry, method)));
                    }
                }
            }
        }

        return links;
    }

    private @Nullable String paramsFile(Operation operation) {
        return operation.schema() == null || operation.schema().params().isEmpty() ? null : paramsDir + operation.schema().params();
    }

    /** Whether the schema has a rule about the input as a whole, which cannot be split between the query and the body. */
    private static boolean isWhole(@Nullable ObjectNode file) {
        return file != null && !SEPARATE.containsAll(file.propertyNames());
    }

    /**
     * The names the query gives. The server takes any name from the query and from the body; a client that follows a
     * link has the names of its href in the query, and the document says the same.
     */
    private Set<String> inQuery(Operation operation, @Nullable ObjectNode file) {
        if (operation.method() == Method.GET || operation.method() == Method.DELETE) {
            return operation.entry().parameters(operation.method());
        }

        return isWhole(file) ? Set.of() : links(operation).stream()
                .flatMap(link -> LinkTemplate.parse(link.link().href()).names().stream()).collect(Collectors.toSet());
    }

    private void describeInput(ObjectNode node, Operation operation, Set<String> description) {
        var path = paramsFile(operation);
        var file = path == null ? null : schemas.read(path);
        var inputs = operation.entry().inputs(operation.method());
        var required = required(operation, path, file);
        var query = inQuery(operation, file);
        var parameters = json.createArrayNode();
        var properties = json.createObjectNode();
        for (var input : inputs) {
            var schema = schema(input, file);
            if (query.contains(input.getName()) && input.getType() != UploadedFile.class) {
                var parameter = parameters.addObject().put("name", input.getName()).put("in", "query");
                if (required.contains(input.getName())) {
                    parameter.put("required", true);
                }

                if (schema.remove("description") instanceof JsonNode text) {
                    parameter.set("description", text);
                }

                parameter.set("schema", schema);
            } else {
                properties.set(input.getName(), schema);
            }
        }

        if (!parameters.isEmpty()) {
            node.set("parameters", parameters);
        }

        if (!properties.isEmpty()) {
            describeBody(node.putObject("requestBody"), operation, file, properties, required);
        } else if (file != null) {
            if (file.get("description") instanceof JsonNode text) {
                description.add(text.asString());
            }

            if (isWhole(file)) {
                description.add("The parameters are also checked together, by the schema `" + schemas.component(paramsDir + operation.schema().params()) + "`.");
            }
        }
    }

    /** What is not sent is null to the schema of the parameters, which may refuse it where the method would not. */
    private Set<String> required(Operation operation, @Nullable String path, @Nullable ObjectNode file) {
        var required = new LinkedHashSet<>(operation.entry().required(operation.method()));
        if (path != null && file != null) {
            var optional = operation.entry().inputs(operation.method()).stream()
                    .filter(input -> !required.contains(input.getName()) && !input.isAnnotationPresent(Default.class) && input.getType() != UploadedFile.class)
                    .map(Parameter::getName).collect(Collectors.toSet());
            required.addAll(schemas.withoutNull(path, optional));
        }

        return required;
    }

    private void describeBody(ObjectNode node, Operation operation, @Nullable ObjectNode file, ObjectNode properties, Set<String> required) {
        var schema = json.createObjectNode();
        if (file != null) {
            // Its $defs are those of the component the references go to
            file.properties().stream().filter(keyword -> !keyword.getKey().equals("$defs")).forEach(keyword -> schema.set(keyword.getKey(), keyword.getValue()));
        }

        schema.put("type", "object").set("properties", properties);
        schema.remove("required");
        var names = properties.propertyNames().stream().filter(required::contains).toList();
        if (!names.isEmpty()) {
            names.forEach(schema.putArray("required")::add);
            node.put("required", true);
        }

        var name = schemas.name(id(operation) + "Input", id(operation) + "Input");
        schemas.components().put(name, schema);
        var content = node.putObject("content");
        var hasFile = operation.entry().inputs(operation.method()).stream().anyMatch(input -> input.getType() == UploadedFile.class);
        for (var type : hasFile ? List.of("multipart/form-data") : List.of("application/json", "application/x-www-form-urlencoded")) {
            SchemaFiles.reference(content.putObject(type).putObject("schema"), name);
        }
    }

    /** What the schema of the parameters says of one, or else what its type does. */
    private ObjectNode schema(Parameter input, @Nullable ObjectNode file) {
        var schema = file != null && file.path("properties").get(input.getName()) instanceof ObjectNode declared ? declared : ofType(input);
        var type = type(input);
        var value = input.getAnnotation(Default.class);
        if (value != null) {
            var values = Arrays.stream(value.value()).map(text -> converter.convert(text, type, input)).toList();
            schema.set("default", json.valueToTree(input.getType() == List.class ? values : values.getFirst()));
        }

        return schema;
    }

    /** The type of one value: that of the parameter, or of what its list holds. */
    private static Class<?> type(Parameter input) {
        var type = ResolvableType.forType(input.getParameterizedType());

        return ClassUtils.resolvePrimitiveIfNecessary(input.getType() == List.class ? type.getGeneric().toClass() : type.toClass());
    }

    private ObjectNode ofType(Parameter input) {
        if (input.getType() != List.class) {
            return ofType(type(input), input);
        }

        var list = json.createObjectNode().put("type", "array");
        var type = type(input);
        list.set("items", type.isRecord() ? row(type) : ofType(type, input));
        if (type.isRecord()) {
            var column = type.getRecordComponents()[0].getName();
            list.put("description", "A form sends the rows as %s[0][%s].".formatted(input.getName(), column));
        }

        return list;
    }

    /** The columns the client fills a row by. A row in a row says only that it is one. */
    private ObjectNode row(Class<?> type) {
        var row = json.createObjectNode().put("type", "object");
        var required = json.createArrayNode();
        var columns = json.createObjectNode();
        for (var column : constructor(type).getParameters()) {
            columns.set(column.getName(), column.getType() == List.class && type(column).isRecord() ? json.createObjectNode().put("type", "array") : schema(column, null));
            if (!column.isAnnotationPresent(Default.class) && !column.getAnnotatedType().isAnnotationPresent(Nullable.class)) {
                required.add(column.getName());
            }
        }

        if (!required.isEmpty()) {
            row.set("required", required);
        }

        row.set("properties", columns);

        return row;
    }

    private static Constructor<?> constructor(Class<?> type) {
        try {
            return type.getDeclaredConstructor(
                    Arrays.stream(type.getRecordComponents()).map(RecordComponent::getType).toArray(Class<?>[]::new));
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Nothing, for a type that it does not know. */
    private ObjectNode ofType(Class<?> type, Parameter input) {
        var schema = json.createObjectNode();
        if (type.isEnum()) {
            var names = schema.put("type", "string").putArray("enum");
            Arrays.stream(type.getEnumConstants()).forEach(constant -> names.add(name((Enum<?>) constant, input)));

            return schema;
        }

        if (type == Integer.class || type == Short.class || type == Byte.class) {
            schema.put("type", "integer").put("format", "int32");
        } else if (type == Long.class) {
            schema.put("type", "integer").put("format", "int64");
        } else if (type == BigInteger.class) {
            schema.put("type", "integer");
        } else if (type == Double.class || type == Float.class || type == BigDecimal.class) {
            schema.put("type", "number");
        } else if (type == Boolean.class) {
            schema.put("type", "boolean");
        } else if (type == String.class || input.isAnnotationPresent(DateTimeFormat.class)) {
            schema.put("type", "string");
        } else if (type == LocalDate.class) {
            schema.put("type", "string").put("format", "date");
        } else if (type == Instant.class || type == OffsetDateTime.class) {
            schema.put("type", "string").put("format", "date-time");
        } else if (type == UUID.class) {
            schema.put("type", "string").put("format", "uuid");
        } else if (type == UploadedFile.class) {
            schema.put("type", "string").put("contentMediaType", "application/octet-stream");
        }

        return schema;
    }

    /** The name JSON has for it, when a request can give that one. */
    private String name(Enum<?> constant, Parameter input) {
        var name = json.valueToTree(constant).asString();
        try {
            return converter.convert(name, constant.getDeclaringClass(), input) == constant ? name : constant.name();
        } catch (RuntimeException e) {
            return constant.name();
        }
    }

    private void describeAnswers(ObjectNode answers, Operation operation) {
        var seen = codes.of(operation.method().name(), operation.path());
        var ranges = seen.headMap(400).isEmpty();
        seen.headMap(300).forEach((code, stories) -> describeSuccess(answers.putObject(code.toString()).put("description", "Done." + in(stories)), operation));
        seen.subMap(300, 400).forEach((code, stories) -> location(
                answers.putObject(code.toString()).put("description", "Done. Another resource has the answer: GET it." + in(stories)), "Its path"));
        if (ranges) {
            describeSuccess(answers.putObject("2XX").put("description", "Done. The resource chooses the code, and does not declare which."), operation);
        }

        if (ranges && operation.method() != Method.GET) {
            location(answers.putObject("3XX").put("description", "Done. Another resource has the answer: GET it."), "Its path");
        }

        if (!operation.entry().inputs(operation.method()).isEmpty()) {
            var refused = answers.putObject("400").put("description", "The input does not fit, or the resource refused it with this code itself.");
            SchemaFiles.reference(refused.putObject("content").putObject(HAL).putObject("schema"), REFUSAL);
        }

        seen.tailMap(401).forEach((code, stories) -> refusal(answers.putObject(code.toString()).put("description", "Refused, and why." + in(stories))));
        answers.putObject("5XX").put("description", "A fault of the server.");
        refusal(answers.putObject("default").put("description", seen.tailMap(401).isEmpty()
                ? "Refused, and why. The resource chooses the code, such as 404 or 409, and does not declare which."
                : "Refused with another code, which no story has seen."));
    }

    private static String in(SortedSet<String> stories) {
        var first = stories.stream().limit(3).collect(Collectors.joining(", "));

        return (stories.size() == 1 ? " Seen in the story " : " Seen in the stories ") + first + (stories.size() > 3 ? " and " + (stories.size() - 3) + " more." : ".");
    }

    private static void refusal(ObjectNode answer) {
        answer.putObject("content").putObject(HAL).putObject("schema").put("type", "object").put("additionalProperties", true);
    }

    private void describeSuccess(ObjectNode success, Operation operation) {
        if (operation.method() != Method.GET) {
            location(success, "The path of the resource that was made, if one was");
        }

        if (body(operation).body() == Download.class) {
            success.putObject("content").putObject("*/*");
        } else if (body(operation).body() != Void.class || !embeds(operation).isEmpty()) {
            SchemaFiles.reference(success.putObject("content").putObject(HAL).putObject("schema"), hal(operation));
        }

        var links = json.createObjectNode();
        for (var link : operation.entry().links(operation.method())) {
            if (isServed(link.href())) {
                describe(links.putObject(plain(link.rel())), link, operation);
            }
        }

        if (!links.isEmpty()) {
            success.set("links", links);
        }
    }

    private static void location(ObjectNode answer, String description) {
        answer.putObject("headers").putObject("Location").put("description", description).putObject("schema").put("type", "string");
    }

    private void describe(ObjectNode node, Link link, Operation from) {
        var template = LinkTemplate.parse(link.href());
        var target = new Operation(registry.get(template.base()), link.method());
        node.put("operationId", id(target));
        var path = paramsFile(target);
        var query = inQuery(target, path == null ? null : schemas.read(path));
        var parameters = json.createObjectNode();
        template.constants().forEach((name, value) -> {
            if (query.contains(name)) {
                parameters.set(name, json.valueToTree(value));
            }
        });
        template.variables().forEach((name, variable) -> {
            if (query.contains(name) && hasBody(body(from), variable)) {
                parameters.put(name, "$response.body#/" + variable);
            }
        });
        if (!parameters.isEmpty()) {
            node.set("parameters", parameters);
        }

        var left = template.names().stream().filter(name -> !parameters.has(name)).toList();
        if (!left.isEmpty()) {
            node.put("description", "The client gives " + String.join(", ", left) + ".");
        }
    }

    /** Whether the schema and the type of the body both have the name: a link is filled by the one, and JSON has the other. */
    private boolean hasBody(Operation operation, String name) {
        var schema = operation.schema();
        if (schema == null || schema.value().isEmpty() || !schemas.read(bodyDir + schema.value()).path("properties").has(name)) {
            return false;
        }

        return !(operation.body() instanceof Class<?> type && type.isRecord())
                || Arrays.stream(((Class<?>) operation.body()).getRecordComponents()).anyMatch(component -> component.getName().equals(name));
    }

    /** The operation whose body it answers with: itself, or what it embeds as {@link Embed#SELF}. */
    private Operation body(Operation operation) {
        return operation.entry().embeds(operation.method()).stream().filter(embed -> embed.rel().equals(Embed.SELF)).findFirst()
                .map(embed -> body(embedded(embed))).orElse(operation);
    }

    private Operation embedded(Embed embed) {
        return new Operation(registry.get(LinkTemplate.parse(embed.src()).base()), Method.GET);
    }

    private Map<String, Operation> embeds(Operation operation) {
        var embeds = new LinkedHashMap<String, Operation>();
        for (var embed : operation.entry().embeds(operation.method())) {
            if (embed.rel().equals(Embed.SELF)) {
                embeds(embedded(embed)).forEach(embeds::putIfAbsent);
            } else {
                embeds.put(embed.rel(), embedded(embed));
            }
        }

        return embeds;
    }

    /** The name of the schema of the body with its {@code _embedded} and {@code _links}. */
    private String hal(Operation operation) {
        var name = schemas.name(id(operation) + "Hal", id(operation) + "Hal");
        if (!schemas.components().containsKey(name)) {
            schemas.components().put(name, halSchema(operation));
        }

        return name;
    }

    private ObjectNode halSchema(Operation operation) {
        var hal = json.createObjectNode().put("type", "object");
        hal.putArray("required").add("_links");
        var properties = hal.putObject("properties");
        var embeds = embeds(operation);
        if (!embeds.isEmpty()) {
            var embedded = properties.putObject("_embedded").put("type", "object").putObject("properties");
            embeds.forEach((rel, target) -> SchemaFiles.reference(embedded.putObject(rel), hal(target)));
        }

        var links = properties.putObject("_links").put("type", "object");
        links.putArray("required").add("self");
        var rels = links.putObject("properties");
        SchemaFiles.reference(rels.putObject("self"), HAL_LINK);
        for (var link : operation.entry().links(operation.method())) {
            var rel = SchemaFiles.reference(rels.putObject(link.rel()), HAL_LINK);
            if (link.method() != Method.GET) {
                rel.putArray("required").add("method");
                rel.putObject("properties").putObject("method").put("const", link.method().name().toLowerCase(Locale.ROOT));
            }
        }

        var body = body(operation);
        if (body.schema() == null || body.schema().value().isEmpty()) {
            return hal;
        }

        var path = bodyDir + body.schema().value();
        if (!isObject(body.body())) {
            SchemaFiles.reference(properties.putObject("value"), schemas.component(path));

            return hal;
        }

        var schema = schemas.read(path);
        if (schema.has("additionalProperties") || schema.has("unevaluatedProperties")) {
            // It allows no _links beside its own names, so they become its own
            schema.withObject("properties").setAll(properties);
            schema.withArray("required").add("_links");
            schema.remove("$defs");

            return schema;
        }

        var whole = json.createObjectNode();
        SchemaFiles.reference(whole.putArray("allOf").addObject(), schemas.component(path));
        whole.withArray("allOf").add(hal);

        return whole;
    }

    /** Whether its names stand in the HAL as they are; the HAL has anything else as {@code value}. */
    private static boolean isObject(Type body) {
        var type = body instanceof ParameterizedType generic ? generic.getRawType() : body;

        return type instanceof Class<?> known && (known.isRecord() || Map.class.isAssignableFrom(known) || known == Object.class);
    }
}
