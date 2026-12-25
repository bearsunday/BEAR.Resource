package street.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.util.HtmlUtils;

/** What the templates need besides the body: the date in Japan, and which page a refusal answers. */
@Component("screen")
public class Screen {
    private static final DateTimeFormatter JAPAN_DATE = DateTimeFormatter.ofPattern("uuuu年M月d日").withZone(ZoneId.of("Asia/Tokyo"));
    private static final Pattern OFFICE = Pattern.compile("/(office-.*|notice-edit|notice-delete)");
    private static final Map<String, String> TITLES = Map.of(
            "/notice", "お知らせ - 商店街のお知らせ",
            "/shop", "お店 - 商店街のお知らせ",
            "/office-notice", "お知らせを直す - 商店街のお知らせ",
            "/office-notices", "事務局のお知らせ - 商店街のお知らせ");

    /** {@code 2026-12-10T23:00:00Z} as {@code 2026年12月11日}. */
    public String japanDate(String utc) {
        return JAPAN_DATE.format(Instant.parse(utc));
    }

    /** Plain text with its line breaks kept, escaped: emit it raw. */
    public String lines(String text) {
        return HtmlUtils.htmlEscape(text, "UTF-8").replaceAll("\\r\\n|\\r|\\n", "<br>$0");
    }

    /** Whether the page belongs to the office, where its link back leads. */
    public boolean office() {
        return OFFICE.matcher(path()).matches();
    }

    /** Whether a form was sent. The error page itself is drawn with a GET. */
    public boolean posted() {
        return "POST".equals(request().getAttribute(RequestDispatcher.ERROR_METHOD));
    }

    /** The title of the page that refused. */
    public String refusedTitle() {
        return TITLES.getOrDefault(path(), "事務局 - 商店街のお知らせ");
    }

    /** The path that was asked for, also while the error page is drawn. */
    public String path() {
        var failed = request().getAttribute(RequestDispatcher.ERROR_REQUEST_URI);

        return failed == null ? request().getRequestURI() : failed.toString();
    }

    private static HttpServletRequest request() {
        return ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
    }
}
