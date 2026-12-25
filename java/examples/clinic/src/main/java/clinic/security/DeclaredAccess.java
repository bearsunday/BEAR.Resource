package clinic.security;

import bear.resource.ResourceRegistry;
import java.util.ArrayList;
import java.util.Arrays;
import org.springframework.aop.framework.Advised;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authorization.method.AuthorizationAdvisor;
import org.springframework.stereotype.Component;

/** Fails closed: the application does not start while an app resource does not say who may use it, or nothing checks what it says. */
@Component
class DeclaredAccess implements SmartInitializingSingleton {
    private final ResourceRegistry registry;

    DeclaredAccess(ResourceRegistry registry) {
        this.registry = registry;
    }

    @Override
    public void afterSingletonsInstantiated() {
        var open = new ArrayList<String>();
        var unchecked = new ArrayList<String>();
        for (var entry : registry.entries()) {
            entry.handlers().forEach((method, handler) -> {
                if (entry.uri().startsWith("app://")
                        && !AnnotatedElementUtils.hasAnnotation(handler, PreAuthorize.class)
                        && !AnnotatedElementUtils.hasAnnotation(handler, OpenToAll.class)) {
                    open.add(method + " " + entry.uri());
                } else if (AnnotatedElementUtils.hasAnnotation(handler, PreAuthorize.class) && !isChecked(entry.instance().get())) {
                    unchecked.add(method + " " + entry.uri());
                }
            });
        }

        if (!open.isEmpty()) {
            throw new IllegalStateException("None of @OpenToAll, @SignedIn, @PatientOnly and @ReceptionOnly on " + open);
        }

        if (!unchecked.isEmpty()) {
            throw new IllegalStateException("Nothing checks who may use " + unchecked + ": @EnableMethodSecurity is missing");
        }
    }

    private static boolean isChecked(Object resource) {
        return resource instanceof Advised proxy && Arrays.stream(proxy.getAdvisors()).anyMatch(advisor -> advisor.getAdvice() instanceof AuthorizationAdvisor);
    }
}
