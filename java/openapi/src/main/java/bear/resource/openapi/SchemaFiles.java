package bear.resource.openapi;

import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;
import tools.jackson.databind.node.StringNode;

/** The JSON Schemas of the application as the {@code components/schemas} of the document. */
final class SchemaFiles {
    private static final String COMPONENTS = "#/components/schemas/";

    private final JsonMapper json;
    /** The same as the starter validates with. */
    private final SchemaRegistry validator = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);
    private final Map<String, String> names = new HashMap<>();
    private final Map<String, JsonNode> components = new TreeMap<>();

    SchemaFiles(JsonMapper json) {
        this.json = json;
    }

    Map<String, JsonNode> components() {
        return components;
    }

    /** The name of a component, the same each time for the same key. */
    String name(String key, String wanted) {
        return names.computeIfAbsent(key, ignored -> {
            var plain = OpenApiDocument.plain(wanted);
            var name = plain;
            for (var i = 2; names.containsValue(name); i++) {
                name = plain + "_" + i;
            }

            return name;
        });
    }

    static ObjectNode reference(ObjectNode schema, String name) {
        return schema.put("$ref", COMPONENTS + name);
    }

    /** The name of the component a file is. */
    String component(String path) {
        var known = names.containsKey(path);
        var name = name(path, path.substring(path.lastIndexOf('/') + 1).replaceFirst("\\.json$", ""));
        if (!known) {
            components.put(name, read(path));
        }

        return name;
    }

    /** The schema in a file, with what it refers to among the components. */
    ObjectNode read(String path) {
        try (var in = new ClassPathResource(path).getInputStream()) {
            if (!(json.readTree(in) instanceof ObjectNode schema)) {
                throw new IllegalStateException(path + " is not a JSON object");
            }

            // The components are 2020-12 by default, and are part of this document
            if (schema.path("$schema").asString("").startsWith("https://json-schema.org/draft/2020-12/")) {
                schema.remove("$schema");
            }

            schema.remove("$id");
            refer(schema, path);

            return schema;
        } catch (IOException e) {
            throw new IllegalStateException("No JSON Schema " + path, e);
        }
    }

    private void refer(JsonNode node, String path) {
        if (node instanceof ObjectNode object && object.get("$ref") instanceof StringNode reference) {
            object.put("$ref", referred(reference.asString(), path));
        }

        node.forEach(child -> refer(child, path));
    }

    private String referred(String reference, String path) {
        var hash = reference.indexOf('#');
        var file = hash < 0 ? reference : reference.substring(0, hash);
        var fragment = hash < 0 ? "" : reference.substring(hash + 1);
        if (URI.create(file).isAbsolute()) {
            return reference;
        }

        var name = component(file.isEmpty() ? path : URI.create(path).resolve(file).toString());

        // An $anchor is a name in the whole document
        return fragment.isEmpty() || fragment.startsWith("/") ? COMPONENTS + name + fragment : "#" + fragment;
    }

    /** The names whose value the schema does not allow to be null, which is what a parameter that was not sent is. */
    Set<String> withoutNull(String path, Set<String> names) {
        var values = json.createObjectNode();
        names.forEach(values::putNull);
        var errors = validator.getSchema(SchemaLocation.of("classpath:" + path)).validate(values.toString(), InputFormat.JSON);

        return errors.stream().map(error -> error.getInstanceLocation().toString().replaceFirst("^/", ""))
                .filter(names::contains).collect(Collectors.toUnmodifiableSet());
    }
}
