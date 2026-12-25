package bear.resource.cache;

import bear.resource.BodyTree;
import bear.resource.ParameterConverter;
import bear.resource.ResourceClient;
import bear.resource.ResourceObserver;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

/** The same when the embeds are read at once. */
@Import(ResourceCacheOnThreadsTest.Threads.class)
class ResourceCacheOnThreadsTest extends ResourceCacheTest {
    @TestConfiguration
    static class Threads {
        @Bean
        ResourceClient.Options resourceClientOptions(ParameterConverter converter, BodyTree trees) {
            return new ResourceClient.Options(
                    ResourceClient.LinkPolicy.SAFE, converter, ResourceObserver.NONE, trees, Thread::startVirtualThread);
        }
    }
}
