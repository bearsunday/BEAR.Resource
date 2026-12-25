package approval.security;

import approval.domain.CurrentUser;
import approval.domain.User;
import bear.resource.ResourceException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;

/** The only place that looks at the SecurityContextHolder. */
@Configuration
class SessionUser {
    @Bean
    @ConditionalOnMissingBean
    CurrentUser currentUser() {
        return () -> {
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.getPrincipal() instanceof User user) {
                return user;
            }

            throw new ResourceException(401, "ログインしてください");
        };
    }
}
