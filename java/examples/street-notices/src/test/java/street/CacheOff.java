package street;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.support.NoOpCacheManager;
import org.springframework.context.annotation.Bean;

/** The goldens of PHP are recorded without a cache: they are what each resource does, whatever was read before. */
@TestConfiguration
class CacheOff {
    @Bean
    CacheManager cacheManager() {
        return new NoOpCacheManager();
    }
}
