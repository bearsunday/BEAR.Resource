package event.security;

import event.domain.CurrentOrganizer;
import event.domain.Organizer;
import bear.resource.ResourceException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.context.SecurityContextHolder;

/** The only place that looks at the SecurityContextHolder. */
@Configuration
class SessionOrganizer {
    @Bean
    @ConditionalOnMissingBean
    CurrentOrganizer currentOrganizer() {
        return () -> {
            var authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.getPrincipal() instanceof Organizer organizer) {
                return organizer;
            }

            throw new ResourceException(401, "ログインしてください");
        };
    }
}
