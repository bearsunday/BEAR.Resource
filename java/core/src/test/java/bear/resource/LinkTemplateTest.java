package bear.resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class LinkTemplateTest {
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "app://self/a                | app://self/a",
            "app://self/a{?x,y}          | app://self/a?x=1&y=b+c",
            "app://self/a{?x,none}       | app://self/a?x=1",
            "app://self/a{?none}         | app://self/a",
            "app://self/a?p={x}          | app://self/a?p=1",
            "app://self/a?p={x}&q=7      | app://self/a?q=7&p=1",
            "app://self/a?q=7{&x}        | app://self/a?q=7&x=1",
            "app://self/a?p={x}{&y}      | app://self/a?p=1&y=b+c",
    })
    void aHrefIsFilledWithTheValuesThereAre(String href, String uri) {
        assertThat(LinkTemplate.parse(href).expand(Map.of("x", 1, "y", "b c"))).hasToString(uri);
    }

    @Test
    void aMissingValueIsNamedByTheParameterTheClientSends() {
        var template = LinkTemplate.parse("app://self/a?post_id={id}&q=7{&x}");

        assertThat(template.names()).containsExactlyInAnyOrder("post_id", "q", "x");
        assertThat(template.missing(Map.of("x", 1))).containsExactly("post_id");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "app://self/a{x}", "app://self/a{&x}", "app://self/a?q=7{?x}", "app://self/a{?}", "app://self/a{?x,}",
            "app://self/a?p={x}{y}", "app://self/a?p=a{x}", "app://self/a#top", "app://self/a?p={x", ""})
    void anythingElseIsRefused(String href) {
        assertThatThrownBy(() -> LinkTemplate.parse(href)).isInstanceOf(LinkException.class);
    }
}
