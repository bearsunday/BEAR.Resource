package street.domain;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import tools.jackson.databind.json.JsonMapper;

/** The rows of the three tables: the memory and the sample database both start from them. */
final class SampleRows {
    record Link(String noticeId, int shopId) {
    }

    private SampleRows() {
    }

    static List<Shop> shops() {
        return load("fake/shop.jsonl", Shop.class);
    }

    static List<Notice> notices() {
        return load("fake/notice.jsonl", Notice.class);
    }

    static List<Link> links() {
        return load("fake/noticeShop.jsonl", Link.class);
    }

    private static <T> List<T> load(String path, Class<T> type) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8).lines()
                    .filter(line -> !line.isBlank())
                    .map(line -> JsonMapper.shared().readValue(line, type))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
