package bear.resource.spring;

import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.JsonNode;

/**
 * The {@code errorMessage} of a schema, as ajv-errors has it: a sentence for all the rules beside it and below, or an
 * object with one for each keyword. The one nearest to the broken rule is taken.
 */
final class SchemaSentences {
    /** What is directly below these has a name of the application, not of JSON Schema. */
    private static final Set<String> NAMED = Set.of("properties", "patternProperties", "dependentSchemas", "$defs", "definitions");

    private final SchemaRegistry registry;

    SchemaSentences(SchemaRegistry registry) {
        this.registry = registry;
    }

    /** Null when the schema has none for this error. */
    @Nullable String of(Schema schema, Error error) {
        var location = schema.getSchemaLocation();
        var node = schema.getSchemaNode();
        var path = error.getEvaluationPath();
        // The path ends with the keyword, so the schema that has it is the one before
        var last = path.getNameCount() - 2;
        var sentence = of(node, error, last < 0, null);
        var parent = "";
        for (var i = 0; i < path.getNameCount(); i++) {
            var name = path.getName(i);
            if (name.equals("$ref") && !NAMED.contains(parent)) {
                var target = registry.getSchema(location.resolve(node.path(name).asString()));
                location = target.getSchemaLocation();
                node = target.getSchemaNode();
            } else {
                node = node.isArray() ? node.path(Integer.parseInt(name)) : node.path(name);
            }

            // properties holds schemas and is none
            sentence = NAMED.contains(name) && !NAMED.contains(parent) ? sentence : of(node, error, i == last, sentence);
            parent = NAMED.contains(parent) ? "" : name;
        }

        return sentence;
    }

    /** What is missing is told by the object that lacks it, and may have a sentence of its own. */
    private static @Nullable String of(JsonNode schema, Error error, boolean isBroken, @Nullable String otherwise) {
        var own = !isBroken || error.getProperty() == null ? null : sentence(schema.path("properties").path(error.getProperty()), error.getKeyword());
        var sentence = own == null ? sentence(schema, error.getKeyword()) : own;

        return sentence == null ? otherwise : sentence;
    }

    private static @Nullable String sentence(JsonNode schema, String keyword) {
        var message = schema.path("errorMessage");

        return message.isString() ? message.asString() : message.path(keyword).asStringOpt().orElse(null);
    }
}
