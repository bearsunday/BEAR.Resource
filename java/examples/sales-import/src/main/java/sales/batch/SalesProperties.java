package sales.batch;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param noticeTo the one address the notices go to
 * @param appUrl where the manager opens the application, without a slash at the end
 */
@ConfigurationProperties("sales")
record SalesProperties(
        @DefaultValue("") String noticeTo,
        @DefaultValue("") String noticeFrom,
        @DefaultValue("http://localhost:8080") String appUrl) {
}
