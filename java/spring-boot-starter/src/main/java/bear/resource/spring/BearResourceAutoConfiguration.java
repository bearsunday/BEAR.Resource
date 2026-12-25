package bear.resource.spring;

import bear.resource.BodyTree;
import bear.resource.DataLoader;
import bear.resource.JsonSchema;
import bear.resource.LinkException;
import bear.resource.ParameterConverter;
import bear.resource.ResourceClient;
import bear.resource.ResourceObserver;
import bear.resource.ResourceRegistry;
import bear.resource.ResourceUri;
import java.util.List;
import java.util.Map;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Role;
import org.springframework.core.MethodParameter;
import org.springframework.core.convert.TypeDescriptor;
import org.springframework.util.ClassUtils;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.json.JsonMapper;

/** Registers every {@link ResourceUri} class of the application and checks their links as it starts. */
@AutoConfiguration
@EnableConfigurationProperties(BearResourceProperties.class)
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

        for (var loader : registry.loadersOfLinks()) {
            registerLoader(registry, loader, beans);
        }

        registry.verifyLinks();

        return registry;
    }

    /** A loader without a bean is left to {@code verifyLinks()}, which names the link. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void registerLoader(ResourceRegistry registry, Class<? extends DataLoader> type, ListableBeanFactory beans) {
        // Asks for names only: a loader is not created yet, as a resource is not
        var names = beans.getBeanNamesForType(type, true, false);
        if (names.length > 1) {
            throw new LinkException(type.getName() + " is the type of more than one bean: " + String.join(", ", names));
        }

        if (names.length == 1) {
            registry.registerLoader((Class) type, () -> beans.getBean(names[0], type));
        }
    }

    @Bean
    @ConditionalOnMissingBean
    ParameterConverter parameterConverter() {
        // Takes the name of an enum in any case, so that it is the same text in a URI and in JSON
        var conversion = new ApplicationConversionService();

        return (value, parameter) -> {
            var converted = conversion.convert(value, new TypeDescriptor(MethodParameter.forParameter(parameter)));
            if (converted == null) {
                throw new IllegalArgumentException("'" + value + "' is empty");
            }

            return converted;
        };
    }

    /** What the JSON of the body has, before it is text. */
    @Bean
    @ConditionalOnMissingBean
    BodyTree bodyTree(JsonMapper json) {
        return body -> switch (body) {
            case List<?> list -> json.convertValue(list, List.class);
            case Map<?, ?> map -> json.convertValue(map, Map.class);
            case Record row -> json.convertValue(row, Map.class);
            case null, default -> body;
        };
    }

    @Bean
    @ConditionalOnMissingBean
    ResourceClient.Options resourceClientOptions(ParameterConverter converter, BodyTree trees, ObjectProvider<ResourceObserver> observer) {
        return new ResourceClient.Options(
                ResourceClient.LinkPolicy.SAFE, converter, observer.getIfAvailable(() -> ResourceObserver.NONE), trees, Runnable::run);
    }

    @Bean
    @ConditionalOnMissingBean
    ResourceClient resourceClient(ResourceRegistry registry, ResourceClient.Options options) {
        return new ResourceClient(registry, options);
    }

    @Bean
    HalRenderer halRenderer(ResourceRegistry registry, BodyTree trees) {
        return new HalRenderer(registry, trees);
    }

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static Advisor jsonSchemaAdvisor(BearResourceProperties properties, ObjectProvider<JsonMapper> json, ObjectProvider<BodyTree> trees) {
        return new DefaultPointcutAdvisor(
                AnnotationMatchingPointcut.forMethodAnnotation(JsonSchema.class),
                new JsonSchemaInterceptor(properties.jsonSchemaDir(), properties.jsonValidateDir(), json, trees));
    }

    /** {@code bear.resource.http=app} answers HTTP requests with the app resources, as HAL; {@code page} with the pages. */
    @Bean
    @ConditionalOnProperty("bear.resource.http")
    SmartInitializingSingleton resourceEndpoint(
            BearResourceProperties properties,
            ResourceRegistry registry,
            ResourceClient client,
            HalRenderer hal,
            BodyTree trees,
            JsonMapper json,
            RequestMappingHandlerMapping requestMappingHandlerMapping) {
        var endpoint = new ResourceEndpoint(client, hal, new PageRenderer(trees), json);

        return () -> endpoint.map(properties.http(), registry, requestMappingHandlerMapping);
    }
}
