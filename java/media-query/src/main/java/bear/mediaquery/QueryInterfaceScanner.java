package bear.mediaquery;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.beans.factory.support.RootBeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.ResourceLoaderAware;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.env.Environment;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.util.ClassUtils;

/**
 * Makes a bean of each interface with {@link DbQuery} methods, unless the application has one that implements it.
 *
 * <p>It is not {@code Ordered}, so it runs when the classes and imports of the application are all bean definitions.
 */
final class QueryInterfaceScanner implements BeanDefinitionRegistryPostProcessor, EnvironmentAware, ResourceLoaderAware {
    private Environment environment = new StandardEnvironment();
    private ResourceLoader resources = new DefaultResourceLoader();

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void setResourceLoader(ResourceLoader resourceLoader) {
        this.resources = resourceLoader;
    }

    @Override
    public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) {
        // Registering needs both the types of the beans there are and the definitions, which this one class has
        var beans = (DefaultListableBeanFactory) registry;
        var sqlDir = environment.getProperty("bear.media-query.sql-dir", "sql/");
        var dir = sqlDir.isEmpty() || sqlDir.endsWith("/") ? sqlDir : sqlDir + '/';
        var problems = new ArrayList<String>();
        for (var type : interfaces(beans)) {
            if (beans.getBeanNamesForType(type, true, false).length > 0) {
                continue;
            }

            var queries = new QueryInterface(type, dir, resources, problems);
            var definition = new RootBeanDefinition();
            definition.setTargetType(type);
            definition.setBeanClass(type);
            definition.setInstanceSupplier(() -> queries.implement(beans));
            beans.registerBeanDefinition(type.getName(), definition);
        }

        if (!problems.isEmpty()) {
            throw new IllegalStateException("Broken queries:\n  " + String.join("\n  ", problems));
        }
    }

    private Set<Class<?>> interfaces(ConfigurableListableBeanFactory beans) {
        var packages = new LinkedHashSet<String>();
        if (AutoConfigurationPackages.has(beans)) {
            packages.addAll(AutoConfigurationPackages.get(beans));
        }

        packages.addAll(List.of(environment.getProperty("bear.media-query.packages", String[].class, new String[0])));

        var types = new LinkedHashSet<Class<?>>();
        var scanner = scanner();
        for (var name : packages) {
            for (var candidate : scanner.findCandidateComponents(name)) {
                types.add(ClassUtils.resolveClassName(String.valueOf(candidate.getBeanClassName()), beans.getBeanClassLoader()));
            }
        }

        return types;
    }

    private ClassPathScanningCandidateComponentProvider scanner() {
        var scanner = new ClassPathScanningCandidateComponentProvider(false, environment) {
            @Override
            protected boolean isCandidateComponent(AnnotatedBeanDefinition definition) {
                return definition.getMetadata().isInterface() && definition.getMetadata().isIndependent();
            }
        };
        scanner.setResourceLoader(resources);
        scanner.addIncludeFilter((reader, factory) -> reader.getAnnotationMetadata().hasAnnotatedMethods(DbQuery.class.getName()));

        return scanner;
    }
}
