package bear.resource.spring;

import bear.resource.JsonSchema;
import java.util.function.Supplier;
import org.aopalliance.intercept.MethodInterceptor;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.util.function.SingletonSupplier;

/** Makes its interceptor at the first request: an advisor is there before most of the application, and must not make the rest be. */
final class JsonSchemaAdvisor extends DefaultPointcutAdvisor {
    private static final long serialVersionUID = 1L;

    JsonSchemaAdvisor(Supplier<JsonSchemaInterceptor> interceptor) {
        super(AnnotationMatchingPointcut.forMethodAnnotation(JsonSchema.class), lazy(SingletonSupplier.of(interceptor)));
    }

    private static MethodInterceptor lazy(SingletonSupplier<JsonSchemaInterceptor> interceptor) {
        return invocation -> interceptor.obtain().invoke(invocation);
    }
}
