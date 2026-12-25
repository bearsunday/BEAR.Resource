package bear.resource.spring;

import static org.assertj.core.api.Assertions.assertThat;

import com.networknt.schema.InputFormat;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.SpecificationVersion;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class SchemaSentencesTest {
    private final SchemaRegistry registry = SchemaRegistry.withDefaultDialect(SpecificationVersion.DRAFT_2020_12);

    private List<@Nullable String> sentences(String schema, String json) {
        var read = registry.getSchema(schema.replace('\'', '"'), InputFormat.JSON);
        var sentences = new SchemaSentences(registry);

        return read.validate(json.replace('\'', '"'), InputFormat.JSON).stream().map(error -> sentences.of(read, error)).toList();
    }

    /** The label of the whole and the label of a row are two fields. */
    @Test
    void whatIsMissingHasTheSentenceOfTheObjectThatLacksItOnly() {
        var row = "{'type': 'object', 'required': ['label'], 'properties': {'label': {'type': 'string'%s}}}";
        var schema = "{'type': 'object', 'properties': {'label': {'type': 'string', 'errorMessage': 'Name the party'},"
                + " 'rows': {'type': 'array', 'items': " + row + "}}}";

        assertThat(sentences(schema.formatted(""), "{'rows': [{}]}")).containsExactly((String) null);
        assertThat(sentences(schema.formatted(", 'errorMessage': 'Name the row'"), "{'rows': [{}]}")).containsExactly("Name the row");
        assertThat(sentences(row.formatted(", 'errorMessage': {'required': 'Name it'}"), "{}")).containsExactly("Name it");
    }
}
