package bear.resource.spring;

import bear.resource.ResourceUri;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryAware;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.context.EnvironmentAware;
import org.springframework.context.ResourceLoaderAware;
import org.springframework.context.annotation.ClassPathBeanDefinitionScanner;
import org.springframework.core.env.Environment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.ResourceLoader;
import org.springframework.core.type.filter.AnnotationTypeFilter;

/** Makes {@link ResourceUri} classes beans, so that the core needs no annotation of Spring. */
final class ResourceScanner implements BeanDefinitionRegistryPostProcessor, BeanFactoryAware, EnvironmentAware, ResourceLoaderAware {
    @org.jspecify.annotations.Nullable
    private BeanFactory beanFactory;

    private Environment environment = new StandardEnvironment();
    private ResourceLoader resources = new DefaultResourceLoader();

    @Override
    public void setBeanFactory(BeanFactory beanFactory) {
        this.beanFactory = beanFactory;
    }

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public void setResourceLoader(ResourceLoader resources) {
        this.resources = resources;
    }

    @Override
    public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) {
        Places.refuseTheOldSetting(environment);
        if (beanFactory == null || !AutoConfigurationPackages.has(beanFactory)) {
            return;
        }

        var scanner = new ClassPathBeanDefinitionScanner(registry, false, environment, resources);
        scanner.addIncludeFilter(new AnnotationTypeFilter(ResourceUri.class));
        scanner.scan(AutoConfigurationPackages.get(beanFactory).toArray(String[]::new));
    }
}
