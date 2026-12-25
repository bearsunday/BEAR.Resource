package bear.resource.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.ResourceClient;
import bear.resource.Response;
import bear.resource.cache.CacheApplication.Store;
import bear.resource.cache.CacheApplication.Title;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/** What is kept is not given to one who may not see it. */
@SpringBootTest
class AuthorizationTest {
    @Autowired
    private ResourceClient client;
    @Autowired
    private Store store;
    @Autowired
    private CacheManager caches;

    @BeforeEach
    void start() {
        caches.getCache(ResourceCache.CACHE).clear();
        store.reads.clear();
    }

    @AfterEach
    void logOut() {
        SecurityContextHolder.clearContext();
    }

    private Response getAs(String role, String uri) {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("user", "", role));

        return client.get(uri);
    }

    @Test
    void theMethodIsCheckedForEveryRequest() {
        assertThat(getAs("ROLE_CHIEF", "app://self/secret").content()).isEqualTo(new Title("A secret"));
        assertThatThrownBy(() -> getAs("ROLE_CLERK", "app://self/secret")).isInstanceOf(AccessDeniedException.class);
        assertThat(getAs("ROLE_CHIEF", "app://self/secret").content()).isEqualTo(new Title("A secret"));
        assertThat(store.reads("secret")).isEqualTo(1);
    }

    @Test
    void aRefusalIsNotKeptForWhoMay() {
        assertThat(getAs("ROLE_CLERK", "app://self/salary").code()).isEqualTo(403);
        assertThat(getAs("ROLE_CHIEF", "app://self/salary").code()).isEqualTo(200);
        assertThat(getAs("ROLE_CLERK", "app://self/salary").code()).isEqualTo(403);
    }

    /** A 304 to the ETag of the whole would show the clerk what the chief before had. */
    @Test
    void anAnswerWithARefusedPartHasNoEtag() {
        var chief = getAs("ROLE_CHIEF", "app://self/office");
        assertThat(chief.embedded().get("salary").content()).isEqualTo(new Title("A salary"));
        assertThat(chief.resource().headers()).containsKey("ETag");

        var clerk = getAs("ROLE_CLERK", "app://self/office");
        assertThat(clerk.embedded().get("salary").code()).isEqualTo(403);
        assertThat(clerk.resource().headers()).doesNotContainKeys("ETag", "Last-Modified");
    }
}
