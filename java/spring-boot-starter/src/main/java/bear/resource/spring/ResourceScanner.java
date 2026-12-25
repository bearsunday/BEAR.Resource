package bear.resource.spring;

import bear.resource.ResourceUri;
import org.springframework.beans.factory.BeanFactory;
import org.springframework.beans.factory.BeanFactoryAware;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.beans.factory.support.BeanDefinitionRegistryPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfigurationPackages;
import org.springframework.context.annotation.ClassPathBeanDefinitionScanner;
import org.springframework.core.type.filter.AnnotationTypeFilter;

/** Makes {@link ResourceUri} classes beans, so that the core needs no annotation of Spring. */
final class ResourceScanner implements BeanDefinitionRegistryPostProcessor, BeanFactoryAware {
    @org.jspecify.annotations.Nullable
    private BeanFactory beanFactory;

    @Override
    public void setBeanFactory(BeanFactory beanFactory) {
        this.beanFactory = beanFactory;
    }

    @Override
    public void postProcessBeanDefinitionRegistry(BeanDefinitionRegistry registry) {
        if (beanFactory == null || !AutoConfigurationPackages.has(beanFactory)) {
            return;
        }

        var scanner = new ClassPathBeanDefinitionScanner(registry, false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(ResourceUri.class));
        scanner.scan(AutoConfigurationPackages.get(beanFactory).toArray(String[]::new));
    }
}
