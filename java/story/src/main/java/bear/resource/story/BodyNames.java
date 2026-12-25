package bear.resource.story;

import bear.resource.Embed;
import bear.resource.JsonSchema;
import bear.resource.LinkTemplate;
import bear.resource.Method;
import bear.resource.ResourceRegistry;
import java.lang.reflect.ParameterizedType;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.BeanProperty;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.jsonFormatVisitors.JsonArrayFormatVisitor;
import tools.jackson.databind.jsonFormatVisitors.JsonFormatVisitable;
import tools.jackson.databind.jsonFormatVisitors.JsonFormatVisitorWrapper;
import tools.jackson.databind.jsonFormatVisitors.JsonObjectFormatVisitor;

/**
 * The names of what a method answers: those of its {@link JsonSchema}, or of the type of its body when it declares none.
 *
 * @param from the schema or the type
 * @param embedded what is embedded in it, by the rel
 */
record BodyNames(String from, Names names, Map<String, BodyNames> embedded) {
    static BodyNames of(ResourceRegistry registry, String uri, Method method, String schemaDir) {
        var entry = registry.get(uri);
        var handler = entry.handler(method);
        var schema = handler.getAnnotation(JsonSchema.class);
        BodyNames body;
        if (schema != null && !schema.value().isEmpty()) {
            body = new BodyNames(schemaDir + schema.value(), new Schemas(schemaDir).names(schema.value()), new LinkedHashMap<>());
        } else {
            var type = ((ParameterizedType) handler.getGenericReturnType()).getActualTypeArguments()[0];
            var names = new Names();
            JsonMapper.shared().acceptJsonFormatVisitor(JsonMapper.shared().constructType(type), new Types(names, new ArrayDeque<>()));
            body = new BodyNames(type.getTypeName(), names, new LinkedHashMap<>());
        }

        for (var embed : entry.embeds(method)) {
            var embedded = of(registry, LinkTemplate.parse(embed.src()).base(), Method.GET, schemaDir);
            if (embed.rel().equals(Embed.SELF)) {
                return embedded;
            }

            body.embedded().put(embed.rel(), embedded);
        }

        return body;
    }

    /** With what is embedded. */
    Names all() {
        var all = new Names();
        all.addAll(names);
        embedded.forEach((rel, body) -> all.add(rel, body.all()));

        return all;
    }

    /** Reads the properties of schema files, and follows their references. */
    private record Schemas(String dir) {
        private Names names(String file) {
            var root = read(file);

            return names(root, root, file, Set.of());
        }

        private JsonNode read(String file) {
            return JsonMapper.shared().readTree(new String(Fixtures.read('/' + dir + file), StandardCharsets.UTF_8));
        }

        private Names names(JsonNode schema, JsonNode root, String file, Set<String> above) {
            var names = new Names();
            schema.path("properties").propertyStream().forEach(it -> names.add(it.getKey(), names(it.getValue(), root, file, above)));
            names.addAll(schema.path("items").isObject() ? names(schema.path("items"), root, file, above) : new Names());
            for (var part : List.of("allOf", "anyOf", "oneOf")) {
                schema.path(part).forEach(one -> names.addAll(names(one, root, file, above)));
            }

            var reference = schema.path("$ref").asString("").split("#", 2);
            var seen = new HashSet<>(above);
            if (!schema.path("$ref").isString() || !seen.add(file + schema.path("$ref").asString())) {
                return names;
            }

            var other = reference[0].isEmpty() ? file : reference[0].substring(reference[0].lastIndexOf('/') + 1);
            var target = reference[0].isEmpty() ? root : read(other);
            names.addAll(names(reference.length == 1 ? target : target.at(reference[1]), target, other, seen));

            return names;
        }
    }

    /** Collects the names JSON has for a type. */
    private static final class Types extends JsonFormatVisitorWrapper.Base {
        private final Names names;
        private final Deque<JavaType> above;

        private Types(Names names, Deque<JavaType> above) {
            this.names = names;
            this.above = above;
        }

        @Override
        public JsonArrayFormatVisitor expectArrayFormat(JavaType type) {
            return new JsonArrayFormatVisitor.Base(getContext()) {
                @Override
                public void itemsFormat(JsonFormatVisitable handler, JavaType elementType) {
                    visit(handler, elementType, names);
                }
            };
        }

        @Override
        public @Nullable JsonObjectFormatVisitor expectObjectFormat(JavaType type) {
            return new JsonObjectFormatVisitor.Base(getContext()) {
                @Override
                public void property(BeanProperty property) {
                    optionalProperty(property);
                }

                @Override
                public void optionalProperty(BeanProperty property) {
                    var inside = new Names();
                    var type = property.getType();
                    visit(getContext().findPrimaryPropertySerializer(type, property), type, inside);
                    names.add(property.getName(), inside);
                }
            };
        }

        private void visit(JsonFormatVisitable handler, JavaType type, Names into) {
            if (above.contains(type)) {
                return;
            }

            above.push(type);
            var visitor = new Types(into, above);
            visitor.setContext(getContext());
            handler.acceptJsonFormatVisitor(visitor, type);
            above.pop();
        }
    }
}
