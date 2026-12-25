package clinic.security;

import bear.resource.ResourceRegistry;
import java.util.ArrayList;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Component;

/** Fails closed: the application does not start while an app resource does not say who may use it. */
@Component
class DeclaredAccess implements SmartInitializingSingleton {
    private final ResourceRegistry registry;

    DeclaredAccess(ResourceRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void afterSingletonsInstantiated() {
        var open = new ArrayList<String>();
        for (var entry : registry.entries()) {
            entry.handlers().forEach((method, handler) -> {
                if (entry.uri().startsWith("app://")
                        && !AnnotatedElementUtils.hasAnnotation(handler, PreAuthorize.class)
                        && !AnnotatedElementUtils.hasAnnotation(handler, OpenToAll.class)) {
                    open.add(method + " " + entry.uri());
                }
            });
        }

        if (!open.isEmpty()) {
            throw new IllegalStateException("None of @OpenToAll, @SignedIn, @PatientOnly and @ReceptionOnly on " + open);
        }
    }
}
