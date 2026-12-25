package bear.resource.spring.input;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import jakarta.servlet.http.HttpServletRequest;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.security.Principal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;

/** A parameter is what a request sends. What Spring MVC would fill with something else must not be filled by whoever asks. */
class InputTypeTest {
    @Configuration
    @EnableAutoConfiguration
    static class Application {
    }

    record User(String name, String role) {
    }

    record Named(String getName) implements Principal {
        @Override
        public String getName() {
            return getName;
        }
    }

    record Order(String item, @AuthenticationPrincipal User by) {
    }

    @Target(ElementType.PARAMETER)
    @Retention(RetentionPolicy.RUNTIME)
    @AuthenticationPrincipal
    @interface Me {
    }

    enum Color { RED }


    @Profile("annotated")
    @ResourceUri("app://self/in")
    static class Annotated {
        Resource<Void> onGet(@AuthenticationPrincipal User user) {
            return Resource.empty();
        }
    }

    @Profile("meta")
    @ResourceUri("app://self/in")
    static class Meta {
        Resource<Void> onGet(@Me @Nullable String user) {
            return Resource.empty();
        }
    }

    @Profile("inside")
    @ResourceUri("app://self/in")
    static class Inside {
        Resource<Void> onGet(Order order) {
            return Resource.empty();
        }
    }

    @Profile("principal")
    @ResourceUri("app://self/in")
    static class OfPrincipal {
        Resource<Void> onGet(@Nullable Principal user) {
            return Resource.empty();
        }
    }

    @Profile("record")
    @ResourceUri("app://self/in")
    static class OfRecord {
        Resource<Void> onGet(Named user) {
            return Resource.empty();
        }
    }

    @Profile("header")
    @ResourceUri("app://self/in")
    static class Header {
        Resource<Void> onGet(@RequestHeader String user) {
            return Resource.empty();
        }
    }

    @Profile("cookie")
    @ResourceUri("app://self/in")
    static class Cookie {
        Resource<Void> onGet(@CookieValue String user) {
            return Resource.empty();
        }
    }

    @Profile("body")
    @ResourceUri("app://self/in")
    static class Body {
        Resource<Void> onGet(@RequestBody User user) {
            return Resource.empty();
        }
    }

    @Profile("param")
    @ResourceUri("app://self/in")
    static class Param {
        Resource<Void> onGet(@RequestParam(name = "user_id", required = false) String user) {
            return Resource.empty();
        }
    }

    @Profile("validated")
    @ResourceUri("app://self/in")
    static class OfValidated {
        Resource<Void> onGet(@Validated User user) {
            return Resource.empty();
        }
    }

    @Profile("servlet")
    @ResourceUri("app://self/in")
    static class Servlet {
        Resource<Void> onGet(@Nullable HttpServletRequest user) {
            return Resource.empty();
        }
    }

    @Profile("fine")
    @ResourceUri("app://self/in")
    static class Fine {
        Resource<Void> onGet(@DateTimeFormat(pattern = "yyyyMMdd") LocalDate day, Color color, UUID id, Locale locale, List<Color> colors,
                StringBuilder own, User user, Object any, char letter, java.time.Duration time) {
            return Resource.empty();
        }
    }

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner().withUserConfiguration(Application.class);

    @ParameterizedTest
    @CsvSource({
        "annotated, @AuthenticationPrincipal, CurrentUser", "meta, @AuthenticationPrincipal, CurrentUser", "inside, @AuthenticationPrincipal, CurrentUser",
        "principal, Principal, CurrentUser", "record, Principal, CurrentUser", "header, @RequestHeader, constructor", "cookie, @CookieValue, constructor",
        "body, @RequestBody, its own name", "param, @RequestParam, its own name", "validated, @Validated, @Valid", "servlet, HttpServletRequest, constructor",
    })
    void whatNoRequestMayFillStopsTheStart(String profile, String what, String instead) {
        runner.withPropertyValues("spring.profiles.active=" + profile).run(context -> assertThat(context).getFailure().rootCause()
                .hasMessageContaining("GET app://self/in").hasMessageContaining(what).hasMessageContaining(instead));
    }

    @Test
    void valuesAreTaken() {
        runner.withPropertyValues("spring.profiles.active=fine").run(context -> assertThat(context).hasNotFailed());
    }
}
