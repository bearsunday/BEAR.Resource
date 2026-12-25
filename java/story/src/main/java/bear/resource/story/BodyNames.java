package bear.resource.story;

import bear.resource.Embed;
import bear.resource.JsonSchema;
import bear.resource.LinkTemplate;
import bear.resource.Method;
import bear.resource.ResourceRegistry;
import java.lang.reflect.ParameterizedType;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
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
 * @param from the schema or the type; nothing for a Resource that does not say its type
 * @param embedded what is embedded in it, by the rel
 */
record BodyNames(String from, Names names, Map<String, BodyNames> embedded) {
    static BodyNames of(ResourceRegistry registry, String uri, Method method, String schemaDir) {
        var entry = registry.get(uri);
        var handler = entry.handler(method);
        var schema = handler.getAnnotation(JsonSchema.class);
        BodyNames body;
        if (schema != null && !schema.value().isEmpty()) {
            body = new BodyNames(schemaDir + schema.value(), Schemas.names(schemaDir + schema.value()), new LinkedHashMap<>());
        } else if (!(handler.getGenericReturnType() instanceof ParameterizedType resource)) {
            body = new BodyNames("", new Names(), new LinkedHashMap<>());
        } else {
            var type = resource.getActualTypeArguments()[0];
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

    /**
     * A schema file, whose properties are read with what it refers to.
     *
     * @param path on the class path
     */
    private record Schemas(String path, String text, JsonNode root) {
        private static Names names(String path) {
            var file = read(path, new String(Fixtures.read('/' + path), StandardCharsets.UTF_8));

            return file.names(file.root, Set.of());
        }

        private static Schemas read(String path, String text) {
            try {
                return new Schemas(path, text, JsonMapper.shared().readTree(text));
            } catch (JacksonException e) {
                throw new AssertionError(path + ':' + e.getLocation().getLineNr() + " is not JSON: " + e.getOriginalMessage(), e);
            }
        }

        private Names names(JsonNode schema, Set<String> above) {
            var names = new Names();
            schema.path("properties").propertyStream().forEach(it -> names.add(it.getKey(), names(it.getValue(), above)));
            names.addAll(schema.path("items").isObject() ? names(schema.path("items"), above) : new Names());
            for (var part : List.of("allOf", "anyOf", "oneOf")) {
                schema.path(part).forEach(one -> names.addAll(names(one, above)));
            }

            var seen = new HashSet<>(above);
            if (schema.path("$ref").isString() && seen.add(path + ' ' + schema.path("$ref").asString())) {
                var reference = schema.path("$ref").asString();
                var hash = reference.indexOf('#');
                var file = hash < 0 ? reference : reference.substring(0, hash);
                var other = file.isEmpty() ? this : other(reference, file);
                names.addAll(other.names(other.at(hash < 0 ? "" : reference.substring(hash + 1), this, reference), seen));
            }

            return names;
        }

        /** The file a reference names, from where this one is. One by a whole URL is the file of its name beside this one. */
        private Schemas other(String reference, String file) {
            String other;
            try {
                var uri = URI.create(file);
                other = new URI(null, null, path, null).resolve(uri.isAbsolute() ? URI.create(file.substring(file.lastIndexOf('/') + 1)) : uri).getPath();
            } catch (IllegalArgumentException | URISyntaxException e) {
                throw new AssertionError(place(reference) + ", which is not a URI", e);
            }

            var content = Fixtures.find('/' + other);
            if (content == null) {
                throw new AssertionError(place(reference) + ", and there is no " + other);
            }

            return read(other, new String(content, StandardCharsets.UTF_8));
        }

        /** @param fragment a JSON Pointer, the name of an {@code $anchor}, or nothing for the whole file */
        private JsonNode at(String fragment, Schemas from, String reference) {
            var name = URLDecoder.decode(fragment.replace("+", "%2B"), StandardCharsets.UTF_8);
            var found = name.isEmpty() || name.startsWith("/") ? root.at(name) : anchored(root, name);
            if (found == null || found.isMissingNode()) {
                throw new AssertionError(from.place(reference) + ", and " + path + " has no such place");
            }

            return found;
        }

        /** Before 2019-09 an anchor is the {@code $id} {@code #name}. */
        private static @Nullable JsonNode anchored(JsonNode node, String name) {
            if (node.path("$anchor").asString("").equals(name) || node.path("$id").asString("").equals('#' + name)) {
                return node;
            }

            return node.valueStream().map(child -> anchored(child, name)).filter(Objects::nonNull).findFirst().orElse(null);
        }

        private String place(String reference) {
            var line = text.lines().takeWhile(it -> !it.contains('"' + reference + '"')).count() + 1;

            return path + ':' + line + " refers to " + reference;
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
