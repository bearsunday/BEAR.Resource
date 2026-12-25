package bear.resource.cache;

import bear.resource.BodyTree;
import bear.resource.ParameterConverter;
import bear.resource.ResourceClient;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.concurrent.DelegatingSecurityContextExecutor;

/** The same when the embeds are read at once, by an executor that hands over who asks. */
@Import(AuthorizationOnThreadsTest.Threads.class)
class AuthorizationOnThreadsTest extends AuthorizationTest {
    @TestConfiguration
    static class Threads {
        @Bean
        ResourceClient.Options resourceClientOptions(ParameterConverter converter, BodyTree trees) {
            return ResourceClient.Options.of(converter).withTrees(trees).withEmbeds(new DelegatingSecurityContextExecutor(Thread::startVirtualThread));
        }
    }
}
