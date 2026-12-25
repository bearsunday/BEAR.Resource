package sales.resource.page;

import bear.resource.Default;
import bear.resource.Embed;
import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import bear.resource.UploadedFile;
import java.util.Map;
import org.jspecify.annotations.Nullable;

@ResourceUri("page://self/imports")
class ImportListPage {
    private final ResourceClient client;

    ImportListPage(ResourceClient client) {
        this.client = client;
    }

    @Embed(rel = Embed.SELF, src = "app://self/imports{?page}")
    Resource<Void> onGet(@Default("1") int page) {
        return Resource.empty();
    }

    Resource<Object> onPost(@Nullable UploadedFile salesFile) {
        Map<String, UploadedFile> files = salesFile == null ? Map.of() : Map.of("salesFile", salesFile);

        return Answer.of(client.request(Method.POST, "app://self/imports", Map.of(), files));
    }
}
