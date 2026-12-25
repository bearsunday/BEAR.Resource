package approval;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.boot.builder.SpringApplicationBuilder;

/** A resource that says who may use it is open to all when nothing reads what it says, as without @EnableMethodSecurity. */
class MethodSecurityTest {
    @Test
    void theApplicationDoesNotStartWithoutIt() {
        var app = new SpringApplicationBuilder(ApprovalApplication.class).profiles("fake").initializers(context -> context.addBeanFactoryPostProcessor(beans -> {
            ((BeanDefinitionRegistry) beans).removeBeanDefinition("preAuthorizeAuthorizationAdvisor");
            ((BeanDefinitionRegistry) beans).removeBeanDefinition("preAuthorizeAuthorizationMethodInterceptor");
        }));

        assertThatThrownBy(() -> app.run("--server.port=0").close()).hasStackTraceContaining("@EnableMethodSecurity");
    }
}
