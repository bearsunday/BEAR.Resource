package bear.resource.cache;

import bear.resource.Method;
import bear.resource.ParameterConverter;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceRegistry;
import bear.resource.ResourceUri;
import bear.resource.spring.BearResourceAutoConfiguration;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.StaticMethodMatcherPointcut;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCache;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Role;
import org.springframework.util.ClassUtils;

/** Keeps the {@link CacheableResource} resources in the {@link CacheManager} of the application, or in memory when it has none. */
@AutoConfiguration(
        after = BearResourceAutoConfiguration.class,
        afterName = "org.springframework.boot.cache.autoconfigure.CacheAutoConfiguration")
public class BearCacheAutoConfiguration {
    @Bean
    @ConditionalOnMissingBean
    CacheManager cacheManager() {
        return new ConcurrentMapCacheManager() {
            @Override
            protected Cache createConcurrentMapCache(String name) {
                return name.equals(ResourceCache.CACHE) ? new ConcurrentMapCache(name, new Limited(), isAllowNullValues()) : super.createConcurrentMapCache(name);
            }
        };
    }

    /**
     * Starts again when it is full: anybody may ask for one page after another. A state or a version that is not there is
     * read or made again, so nothing is out of date for it.
     */
    private static final class Limited extends ConcurrentHashMap<Object, Object> {
        private static final long serialVersionUID = 1L;
        private static final int MOST = 10_000;

        @Override
        public Object put(Object key, Object value) {
            makeRoom();

            return super.put(key, value);
        }

        @Override
        public @Nullable Object putIfAbsent(Object key, Object value) {
            makeRoom();

            return super.putIfAbsent(key, value);
        }

        private void makeRoom() {
            if (mappingCount() >= MOST) {
                clear();
            }
        }
    }

    @Bean
    ResourceCache resourceCache(ResourceRegistry registry, ParameterConverter converter, CacheManager manager) {
        var cache = manager.getCache(ResourceCache.CACHE);
        if (cache == null) {
            throw new IllegalStateException("The CacheManager has no cache " + ResourceCache.CACHE);
        }

        return new ResourceCache(registry, converter, cache);
    }

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static Advisor resourceCacheAdvisor(
            ObjectProvider<ResourceCache> cache, ObjectProvider<ResourceRegistry> registry, ObjectProvider<ResourceClient.Options> options) {
        var advisor = new DefaultPointcutAdvisor(new Handlers(), new CacheInterceptor(cache, registry, options));
        advisor.setOrder(ResourceCache.ORDER);

        return advisor;
    }

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    static ReadingOptions resourceReadingOptions(ObjectProvider<ResourceCache> cache) {
        return new ReadingOptions(cache);
    }

    /** onGet of the cacheable resources, and the methods that may change one. */
    private static final class Handlers extends StaticMethodMatcherPointcut {
        @Override
        public boolean matches(java.lang.reflect.Method method, Class<?> targetClass) {
            var type = ClassUtils.getUserClass(targetClass);
            if (!type.isAnnotationPresent(ResourceUri.class) || method.getDeclaringClass() != type || method.getReturnType() != Resource.class) {
                return false;
            }

            var verb = Arrays.stream(Method.values()).filter(value -> value.handlerName().equals(method.getName())).findFirst();

            return verb.isPresent() && (type.isAnnotationPresent(CacheableResource.class)
                    || verb.get() != Method.GET && method.getAnnotationsByType(Purge.class).length > 0);
        }
    }
}
