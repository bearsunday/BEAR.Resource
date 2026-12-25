package bear.resource.spring;

import bear.resource.ParameterConverter;
import bear.resource.ResourceClient;
import bear.resource.ResourceObserver;
import bear.resource.ResourceRegistry;
import bear.resource.ResourceUri;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.core.convert.TypeDescriptor;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.core.MethodParameter;
import org.springframework.util.ClassUtils;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.json.JsonMapper;

/** Registers every {@link ResourceUri} class of the application and checks their links as it starts. */
@AutoConfiguration
public class BearResourceAutoConfiguration {
    @Bean
    static ResourceScanner bearResourceScanner() {
        return new ResourceScanner();
    }

    @Bean
    ResourceRegistry resourceRegistry(ListableBeanFactory beans) {
        var registry = new ResourceRegistry();
        for (var name : beans.getBeanNamesForAnnotation(ResourceUri.class)) {
            var type = beans.getType(name, false);
            if (type != null) {
                // The bean may be a proxy, as with @Transactional, and is not created yet: it may ask for the client
                registry.register(ClassUtils.getUserClass(type), () -> beans.getBean(name));
            }
        }

        registry.verifyLinks();

        return registry;
    }

    @Bean
    @ConditionalOnMissingBean
    ParameterConverter parameterConverter() {
        var conversion = new DefaultConversionService();

        return (value, parameter) -> {
            var converted = conversion.convert(value, new TypeDescriptor(MethodParameter.forParameter(parameter)));
            if (converted == null) {
                throw new IllegalArgumentException("'" + value + "' is empty");
            }

            return converted;
        };
    }

    @Bean
    @ConditionalOnMissingBean
    ResourceClient resourceClient(ResourceRegistry registry, ParameterConverter converter, ObjectProvider<ResourceObserver> observer) {
        return new ResourceClient(registry, converter, observer.getIfAvailable(() -> ResourceObserver.NONE), ResourceClient.LinkPolicy.SAFE);
    }

    /** {@code bear.resource.http=true} answers HTTP requests with the resources, as HAL. */
    @Bean
    @ConditionalOnProperty("bear.resource.http")
    HalEndpoint halEndpoint(ResourceRegistry registry, ResourceClient client, JsonMapper json, RequestMappingHandlerMapping mapping) {
        return new HalEndpoint(registry, client, json, mapping);
    }
}
