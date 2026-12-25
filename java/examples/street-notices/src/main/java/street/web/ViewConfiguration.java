package street.web;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.view.BeanNameViewResolver;

/**
 * A view bean comes before a template, whatever the request accepts: the feed is HAL also to a browser.
 *
 * <p>The bean has the name of the resolver of Spring Boot that chooses by the Accept header, and takes its place.
 */
@Configuration
class ViewConfiguration {
    @Bean
    BeanNameViewResolver viewResolver() {
        var resolver = new BeanNameViewResolver();
        resolver.setOrder(Ordered.HIGHEST_PRECEDENCE);

        return resolver;
    }
}
