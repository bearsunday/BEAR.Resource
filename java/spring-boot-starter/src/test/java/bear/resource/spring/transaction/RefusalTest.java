package bear.resource.spring.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceException;
import bear.resource.spring.BearResourceAutoConfiguration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.support.TransactionTemplate;

/** A resource that refuses leaves nothing of what it wrote in its transaction, as if it had thrown. */
@SpringBootTest
class RefusalTest {
    @Autowired
    private ResourceClient client;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactions;

    @BeforeEach
    void empty() {
        jdbc.update("DELETE FROM written");
    }

    @ParameterizedTest
    @CsvSource({
        "PUT, app://self/on-method, 409", "PUT, app://self/on-method, 500", "POST, app://self/on-class, 404", "GET, app://self/on-method, 404",
    })
    void aRefusalIsRolledBack(Method method, String uri, int code) {
        assertThat(client.request(method, uri, Map.of("code", code)).code()).isEqualTo(code);
        assertThat(written()).isEmpty();
    }

    @Test
    void anAnswerIsCommitted() {
        client.request(Method.PUT, "app://self/on-method?code=303");
        client.request(Method.POST, "app://self/on-class?code=303");
        assertThat(written()).containsExactly("OnClass", "OnMethod");
    }

    /** Its own SQL was committed as it ran. */
    @Test
    void withoutATransactionNothingIsRolledBack() {
        client.request(Method.PUT, "app://self/without?code=409");
        assertThat(written()).containsExactly("Without");
    }

    /** Everything of the one transaction goes, and the answer is the refusal, not an exception. */
    @Test
    void aCallerThatGivesTheRefusalOnIsRolledBackWithIt() {
        assertThat(outer(Method.PUT, "app://self/on-method?code=409", false)).isEqualTo(409);
        assertThat(written()).isEmpty();
    }

    /** As when the other had thrown and the caller had caught it: Spring does not commit half of a transaction. */
    @Test
    void aCallerCannotGoOnInATransactionARefusalHasEnded() {
        assertThatThrownBy(() -> outer(Method.PUT, "app://self/on-method?code=409", true)).isInstanceOf(UnexpectedRollbackException.class);
        assertThat(written()).isEmpty();
    }

    @Test
    void aCallerGoesOnAfterARefusalInATransactionOfItsOwn() {
        assertThat(outer(Method.PUT, "app://self/nested?code=409", true)).isEqualTo(303);
        assertThat(written()).containsExactly("Outer");
    }

    /** Such as a count of failed sign-ins. */
    @Test
    void whatIsWrittenApartIsKept() {
        assertThat(client.request(Method.PUT, "app://self/failing").code()).isEqualTo(403);
        assertThat(written()).containsExactly("Apart");
    }

    /** A GET changes nothing, so that what it does not find does not end what its caller writes. */
    @Test
    void aCallerGoesOnAfterAGetThatFoundNothing() {
        assertThat(outer(Method.GET, "app://self/on-method?code=404", true)).isEqualTo(303);
        assertThat(written()).contains("Outer");
    }

    /** It says nothing of the transaction of its caller, which is not a resource. */
    @Test
    void aResourceWithoutATransactionLeavesThatOfItsCaller() {
        new TransactionTemplate(transactions).executeWithoutResult(status ->
                assertThat(client.request(Method.PUT, "app://self/without?code=409").code()).isEqualTo(409));
        assertThat(written()).containsExactly("Without");
    }

    /** The mistake is found after the method, and still before anything is committed, whichever advisor is there first. */
    @Test
    void aBodyThatBreaksItsSchemaIsRolledBack() {
        for (var configurations : new Class<?>[][] {{Shop.class}, {BearResourceAutoConfiguration.class, Shop.class}}) {
            new WebApplicationContextRunner().withUserConfiguration(configurations).run(context -> {
                assertThatThrownBy(() -> context.getBean(ResourceClient.class).request(Method.PUT, "app://self/misfit"))
                        .isInstanceOf(ResourceException.class);
                assertThat(Shop.written(context.getBean(JdbcTemplate.class))).isEmpty();
            });
        }
    }

    @Test
    void aResourceInACircleOfBeansIsRolledBackToo() {
        new WebApplicationContextRunner().withUserConfiguration(Shop.class)
                .withAllowCircularReferences(true).withPropertyValues("spring.profiles.active=circle").run(context -> {
                    assertThat(context.getBean(ResourceClient.class).request(Method.PUT, "app://self/circle?code=409").code()).isEqualTo(409);
                    assertThat(Shop.written(context.getBean(JdbcTemplate.class))).isEmpty();
                });
    }

    private int outer(Method method, String inner, boolean goOn) {
        return client.request(Method.PUT, "app://self/outer", Map.of("method", method, "inner", inner, "goOn", goOn)).code();
    }

    private List<String> written() {
        return Shop.written(jdbc);
    }
}
