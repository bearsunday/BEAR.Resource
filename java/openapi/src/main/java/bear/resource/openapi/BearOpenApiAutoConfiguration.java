package bear.resource.openapi;

import bear.resource.ParameterConverter;
import bear.resource.ResourceRegistry;
import bear.resource.spring.BearResourceAutoConfiguration;
import bear.resource.spring.BearResourceProperties;
import jakarta.servlet.ServletContext;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.json.JsonMapper;

/**
 * Describes the app resources at {@code /openapi.json}, when HTTP answers with them. {@code bear.resource.openapi.enabled=false}
 * turns it off.
 */
@AutoConfiguration(after = BearResourceAutoConfiguration.class)
@ConditionalOnExpression("!'${bear.resource.http.app:}'.isBlank()")
@ConditionalOnBooleanProperty(name = "bear.resource.openapi.enabled", matchIfMissing = true)
public class BearOpenApiAutoConfiguration {
    /** Made as the application starts, so that a schema that is not there is found then. */
    @Bean
    OpenApiEndpoint openApiEndpoint(
            ResourceRegistry registry,
            BearResourceProperties properties,
            ParameterConverter converter,
            JsonMapper json,
            ServletContext servlet,
            @Value("${spring.application.name:API}") String title,
            @Value("${spring.application.version:0}") String version,
            @Value("${bear.resource.openapi.stories:}") String stories) {
        var schemas = new SchemaFiles(json);
        var document = new OpenApiDocument(registry, schemas, properties.jsonSchemaDir(), properties.jsonValidateDir(), converter, json);

        var place = servlet.getContextPath() + properties.http().app().replaceFirst("/$", "");

        return new OpenApiEndpoint(document.of(title, version, place, stories.isEmpty() ? new StoryCodes() : StoryCodes.read(Path.of(stories), place)));
    }
}
