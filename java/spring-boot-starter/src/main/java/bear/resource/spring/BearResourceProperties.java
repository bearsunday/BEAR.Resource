package bear.resource.spring;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param http where the resources are on HTTP
 * @param jsonSchemaDir the classpath directory of the schemas of bodies
 * @param jsonValidateDir the classpath directory of the schemas of parameters
 */
@ConfigurationProperties("bear.resource")
public record BearResourceProperties(
        @DefaultValue Http http,
        @DefaultValue("json_schema/") String jsonSchemaDir,
        @DefaultValue("json_validate/") String jsonValidateDir) {
    /**
     * @param app the path the app resources are below, as HAL: {@code /api}, or {@code /}; when empty they are not on HTTP
     * @param page the path the pages are below, as a rule {@code /}; when empty they are not on HTTP
     */
    public record Http(@DefaultValue("") String app, @DefaultValue("") String page) {
    }
}
