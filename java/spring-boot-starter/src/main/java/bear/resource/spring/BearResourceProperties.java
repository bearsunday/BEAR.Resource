package bear.resource.spring;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param http the scheme of the resources that answer HTTP requests, {@code app} or {@code page}; none when empty
 * @param jsonSchemaDir the classpath directory of the schemas of bodies
 * @param jsonValidateDir the classpath directory of the schemas of parameters
 */
@ConfigurationProperties("bear.resource")
public record BearResourceProperties(
        @DefaultValue("") String http,
        @DefaultValue("json_schema/") String jsonSchemaDir,
        @DefaultValue("json_validate/") String jsonValidateDir) {
}
