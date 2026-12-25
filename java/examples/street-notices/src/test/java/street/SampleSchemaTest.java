package street;

import static org.assertj.core.api.Assertions.assertThat;

import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaLocation;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;

/** A sample of PHP in var/fake is a response its schema accepts here too. */
class SampleSchemaTest {
    @ParameterizedTest
    @ValueSource(strings = {"notice", "noticeFeed", "noticeList", "noticeRef", "officeNotice", "officeNoticeList", "shop", "shopList"})
    void aSampleMatchesItsSchema(String name) throws Exception {
        var schema = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12)
                .getSchema(SchemaLocation.of("classpath:json_schema/" + name + ".json"));
        var sample = new ClassPathResource("samples/" + name + ".json").getContentAsString(StandardCharsets.UTF_8);

        assertThat(schema.validate(sample, InputFormat.JSON, context -> context.executionConfig(config -> config.formatAssertionsEnabled(true)))).isEmpty();
    }
}
