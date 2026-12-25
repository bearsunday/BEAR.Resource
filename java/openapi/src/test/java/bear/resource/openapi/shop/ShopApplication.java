package bear.resource.openapi.shop;

import static bear.resource.Method.POST;
import static bear.resource.Method.PUT;

import bear.resource.Default;
import bear.resource.Download;
import bear.resource.Embed;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import bear.resource.UploadedFile;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** One resource for each way a declaration can be. */
@SpringBootApplication
public class ShopApplication {
    record Shop(int shopId, String name, String address) {
    }

    record Text(String text) {
    }

    enum Kind {
        @JsonProperty("memo") MEMO,
        @JsonProperty("alert") ALERT
    }

    /** {@code wip} is a name no request can give it by. */
    enum Phase {
        @JsonProperty("in-progress") IN_PROGRESS,
        @JsonProperty("wip") OPEN
    }

    @ResourceUri("app://self/shop")
    static class ShopResource {
        @Link(rel = "goTags", href = "app://self/shop/tags{?shopId}")
        @Link(rel = "goNight", href = "app://self/shop/tags?shopId=9")
        @Link(rel = "goSearch", href = "app://self/search{?day}")
        @Link(rel = "doNote", href = "app://self/shop{?shopId}", method = POST)
        @Link(rel = "doMove", href = "app://self/range?from={shopId}", method = PUT)
        @Embed(rel = "tags", src = "app://self/shop/tags{?shopId}")
        @JsonSchema("shop.json")
        Resource<Shop> onGet(int shopId) {
            return switch (shopId) {
                case 1 -> Resource.ok(new Shop(1, "Cafe", "1-2-3"));
                case 2 -> Resource.ok(new Shop(2, "Cafe", "x"));
                default -> Resource.notFound(Map.of("message", "No shop", "shopId", shopId));
            };
        }

        @JsonSchema(value = "note.json", params = "note.json")
        Resource<Text> onPost(int shopId, String text, @Nullable String color, @Nullable Integer size, @Default("memo") Kind kind) {
            return Resource.created("/shop?shopId=" + shopId, new Text(text + ' ' + color + ' ' + size + ' ' + kind));
        }
    }

    @ResourceUri("app://self/shop/tags")
    static class TagsResource {
        @JsonSchema("tags.json")
        Resource<List<String>> onGet(int shopId) {
            return Resource.ok(List.of("open", "new"));
        }
    }

    @ResourceUri("app://self/search")
    static class SearchResource {
        Resource<Text> onGet(@Default("in-progress") Phase phase, @Nullable LocalDate day, @Default("10") int size, @Default({"memo", "alert"}) List<Kind> kinds) {
            return Resource.ok(new Text(phase + " " + day + " " + size + " " + kinds.size()));
        }
    }

    record Line(String item, @Default("1") int count, @Nullable List<String> notes) {
    }

    @ResourceUri("app://self/order")
    static class OrderResource {
        Resource<Text> onPost(List<Line> lines) {
            return Resource.ok(new Text(lines.size() + " " + lines.getFirst().count()));
        }
    }

    @ResourceUri("app://self/range")
    static class RangeResource {
        @JsonSchema(params = "range.json")
        Resource<Text> onGet(@Nullable Integer from, @Nullable Integer to) {
            return Resource.ok(new Text(from + "-" + to));
        }

        @JsonSchema(params = "range.json")
        Resource<Void> onPut(@Nullable Integer from, @Nullable Integer to) {
            return Resource.seeOther("/range?from=" + from);
        }
    }

    @ResourceUri("app://self/photo")
    static class PhotoResource {
        Resource<Download> onGet() {
            return Resource.ok(new Download("a.txt", "text/plain", new byte[] {'a'}));
        }

        Resource<Void> onPost(String title, @Nullable UploadedFile photo) {
            return photo == null ? Resource.conflict(Map.of("message", "No photo")) : Resource.seeOther("/photo");
        }
    }

    @ResourceUri("app://self/first")
    static class FirstResource {
        @Embed(rel = Embed.SELF, src = "app://self/shop?shopId=1")
        Resource<Void> onGet() {
            return Resource.empty();
        }
    }

    @ResourceUri("page://self/shop")
    static class ShopPage {
        Resource<Void> onGet() {
            return Resource.empty();
        }
    }
}
