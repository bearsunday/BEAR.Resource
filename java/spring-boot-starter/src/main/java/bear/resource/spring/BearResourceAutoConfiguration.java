package bear.resource.spring;

import bear.resource.BodyTree;
import bear.resource.DataLoader;
import bear.resource.LinkException;
import bear.resource.ParameterConverter;
import bear.resource.ResourceClient;
import bear.resource.ResourceObserver;
import bear.resource.ResourceRegistry;
import bear.resource.ResourceUri;
import jakarta.servlet.DispatcherType;
import jakarta.validation.Validator;
import java.util.List;
import java.util.Map;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.springframework.aop.Advisor;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.AnyNestedCondition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.convert.ApplicationConversionService;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.boot.webmvc.autoconfigure.error.ErrorMvcAutoConfiguration;
import org.springframework.boot.webmvc.error.ErrorAttributes;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Role;
import org.springframework.core.Ordered;
import org.springframework.core.ResolvableType;
import org.springframework.core.convert.TypeDescriptor;
import org.springframework.transaction.interceptor.TransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.util.ClassUtils;
import org.springframework.web.servlet.ViewResolver;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.json.JsonMapper;

/** Registers every {@link ResourceUri} class of the application and checks their links as it starts. */
@AutoConfiguration(before = ErrorMvcAutoConfiguration.class)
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
        BodyTypes.verify(registry);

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

        return (value, type, parameter) -> {
            var converted = conversion.convert(value, new TypeDescriptor(ResolvableType.forClass(type), type, parameter.getAnnotations()));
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
        return ResourceClient.Options.of(converter).withTrees(trees).withObserver(observer.getIfAvailable(() -> ResourceObserver.NONE));
    }

    /**
     * The client of the application, which follows no write. Primary and not conditional: another one, such as that of a
     * test, must not take its place in a page. How it works is for {@link ResourceClient.Options}.
     */
    @Bean
    @Primary
    ResourceClient resourceClient(ResourceRegistry registry, ResourceClient.Options options) {
        return new ResourceClient(registry, options);
    }

    @Bean
    HalRenderer halRenderer(ResourceRegistry registry, BodyTree trees, Places places) {
        return new HalRenderer(registry, trees, places);
    }

    @Bean
    Places bearResourcePlaces(BearResourceProperties properties) {
        return Places.of(properties.http());
    }

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static Advisor jsonSchemaAdvisor(ObjectProvider<BearResourceProperties> settings, ObjectProvider<JsonMapper> json, ObjectProvider<BodyTree> trees) {
        return new JsonSchemaAdvisor(() -> {
            var properties = settings.getObject();

            return new JsonSchemaInterceptor(properties.jsonSchemaDir(), properties.jsonValidateDir(), json, trees);
        });
    }

    @Bean
    InputMessages inputMessages(MessageSource messages) {
        return new InputMessages(messages);
    }

    /** Gives {@code templates/error.html} the {@code errors} of an input. */
    @Bean
    @ConditionalOnMissingBean(ErrorAttributes.class)
    InputErrorAttributes errorAttributes(InputMessages messages) {
        return new InputErrorAttributes(messages);
    }

    /** An application without spring-tx has no transaction to roll back. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(TransactionInterceptor.class)
    static class Transactions {
        @Bean
        static RollbackOnRefusal rollbackOnRefusal(ObjectProvider<TransactionAttributeSource> transactions) {
            return new RollbackOnRefusal(transactions);
        }
    }

    /** What a resource declares with Bean Validation, on an input or a parameter, is checked before the method is called. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(Validator.class)
    static class Validation {
        @Bean
        @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
        static Advisor validInputAdvisor(ObjectProvider<Validator> validator) {
            return ValidInput.advisor(validator);
        }

        @Bean
        SmartInitializingSingleton validatorOfResources(ResourceRegistry registry, ObjectProvider<Validator> validator) {
            return () -> ValidInput.requireValidator(registry, validator);
        }
    }

    /** Only Tomcat says why it did not read a form; with another server the form fails as it does without this starter. */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(InvalidParameterException.class)
    @Conditional(OnHttp.class)
    static class TomcatUploads {
        @Bean
        FilterRegistrationBean<OversizedUploadFilter> oversizedUploadFilter(
                Places places,
                ObjectProvider<ResourceRegistry> registry,
                ObjectProvider<OversizedUpload> refusal,
                MessageSource messages,
                ObjectProvider<HalRenderer> hal,
                ObjectProvider<BodyTree> trees,
                ObjectProvider<JsonMapper> json,
                ObjectProvider<ViewResolver> views) {
            var registration = new FilterRegistrationBean<>(
                    new OversizedUploadFilter(places, registry, refusal, messages, hal, trees, json, views));
            // After the character encoding is set, and before Spring Security reads the form for the CSRF token
            registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 10);

            return registration;
        }
    }

    /** An application may use its resources without HTTP. */
    static final class OnHttp extends AnyNestedCondition {
        OnHttp() {
            super(ConfigurationPhase.REGISTER_BEAN);
        }

        @ConditionalOnProperty("bear.resource.http.app")
        static class App {
        }

        @ConditionalOnProperty("bear.resource.http.page")
        static class Page {
        }
    }

    @Bean
    @Conditional(OnHttp.class)
    FilterRegistrationBean<ErrorFormatFilter> errorFormatFilter(Places places, ObjectProvider<ResourceRegistry> registry) {
        var registration = new FilterRegistrationBean<>(new ErrorFormatFilter(places, registry));
        registration.setDispatcherTypes(DispatcherType.ERROR);

        return registration;
    }

    /** {@code bear.resource.http.app=/api} answers HTTP requests below it with the app resources, as HAL; {@code page} with the pages. */
    @Bean
    @Conditional(OnHttp.class)
    SmartInitializingSingleton resourceEndpoint(
            Places places,
            ResourceRegistry registry,
            ResourceClient client,
            HalRenderer hal,
            BodyTree trees,
            JsonMapper json,
            InputMessages messages,
            RequestMappingHandlerMapping requestMappingHandlerMapping) {
        var endpoint = new ResourceEndpoint(client, hal, new PageRenderer(trees, places), places, json, messages);

        return () -> endpoint.map(registry, requestMappingHandlerMapping);
    }
}
