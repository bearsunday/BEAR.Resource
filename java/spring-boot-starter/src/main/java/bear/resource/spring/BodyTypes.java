package bear.resource.spring;

import bear.resource.Download;
import bear.resource.LinkException;
import bear.resource.ResourceRegistry;
import java.lang.annotation.Annotation;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.BeanUtils;

/** Looks at the bodies the resource methods declare, as far as their types say. */
final class BodyTypes {
    /** By its name: an application without JPA has no such class. */
    private static final String ENTITY = "jakarta.persistence.Entity";

    private static final Log LOG = LogFactory.getLog(BodyTypes.class);

    private BodyTypes() {
    }

    static void verify(ResourceRegistry registry) {
        var broken = new ArrayList<String>();
        for (var entry : registry.entries()) {
            entry.handlers().forEach((method, handler) -> {
                if (!(handler.getGenericReturnType() instanceof ParameterizedType resource)) {
                    return;
                }

                var body = resource.getActualTypeArguments()[0];
                var entity = entity(body, new HashSet<>());
                if (entity != null) {
                    broken.add("%s %s has the @Entity %s in its body".formatted(method, entry.uri(), entity.getName()));
                } else if (raw(body) instanceof Class<?> type && !hasNames(type)) {
                    LOG.warn(("%s %s has a %s as its body. Neither a link nor a page finds a name in it, and its JSON is below \"value\": "
                            + "give a record, a Map or a List").formatted(method, entry.uri(), type.getName()));
                }
            });
        }

        if (!broken.isEmpty()) {
            throw new LinkException("An entity is read where its session has ended, and again through what it refers to. Copy what is to be shown to a record:\n  "
                    + String.join("\n  ", broken));
        }
    }

    /** The entity a type is, holds, or has in a component. */
    private static @Nullable Class<?> entity(Type type, Set<Type> seen) {
        if (!seen.add(type)) {
            return null;
        }

        if (raw(type) instanceof Class<?> own && Arrays.stream(own.getAnnotations()).map(Annotation::annotationType).map(Class::getName).anyMatch(ENTITY::equals)) {
            return own;
        }

        var held = type instanceof ParameterizedType generic ? Arrays.stream(generic.getActualTypeArguments()) : Stream.<Type>empty();
        var components = raw(type) instanceof Class<?> own && own.isRecord()
                ? Arrays.stream(own.getRecordComponents()).map(RecordComponent::getGenericType) : Stream.<Type>empty();
        for (var part : Stream.concat(held, components).toList()) {
            var entity = entity(part, seen);
            if (entity != null) {
                return entity;
            }
        }

        return null;
    }

    private static @Nullable Class<?> raw(Type type) {
        return (type instanceof ParameterizedType generic ? generic.getRawType() : type) instanceof Class<?> own ? own : null;
    }

    /** Whether it is what a body is meant to be. An Object says nothing, and a value alone is meant. */
    private static boolean hasNames(Class<?> type) {
        return type == Object.class || type == Download.class || type.isRecord() || Map.class.isAssignableFrom(type)
                || Collection.class.isAssignableFrom(type) || BeanUtils.isSimpleValueType(type) || type == Void.class;
    }
}
