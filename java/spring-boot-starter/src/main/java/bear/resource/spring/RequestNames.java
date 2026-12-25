package bear.resource.spring;

import java.util.Arrays;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.AnnotationIntrospector;
import tools.jackson.databind.PropertyName;
import tools.jackson.databind.cfg.MapperConfig;
import tools.jackson.databind.introspect.Annotated;
import tools.jackson.databind.introspect.AnnotatedMember;
import tools.jackson.databind.introspect.NopAnnotationIntrospector;
import tools.jackson.databind.json.JsonMapper;

/** Writes a record by the names of its components, which are those of a request, whatever its JSON has. */
final class RequestNames extends NopAnnotationIntrospector {
    private static final long serialVersionUID = 1L;

    /** What else the application says of its JSON, such as a value that the record makes for its schema, stays. */
    static JsonMapper of(JsonMapper json) {
        var builder = json.rebuild();

        return builder.annotationIntrospector(AnnotationIntrospector.pair(new RequestNames(), builder.annotationIntrospector())).build();
    }

    @Override
    public @Nullable PropertyName findNameForSerialization(MapperConfig<?> config, Annotated annotated) {
        return annotated instanceof AnnotatedMember member && member.getDeclaringClass().isRecord()
                && Arrays.stream(member.getDeclaringClass().getRecordComponents()).anyMatch(component -> component.getName().equals(member.getName()))
                ? PropertyName.construct(member.getName()) : null;
    }
}
