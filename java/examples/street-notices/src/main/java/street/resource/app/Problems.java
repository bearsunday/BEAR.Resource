package street.resource.app;

import bear.resource.Resource;
import java.util.List;
import java.util.Map;

/** Why a request was refused. The pages say it in their own words. */
final class Problems {
    private Problems() {
    }

    static <T> Resource<T> noticeNotFound(String noticeId) {
        return Resource.notFound(Map.of("message", "Notice not found", "noticeId", noticeId));
    }

    static <T> Resource<T> shopNotFound(int shopId) {
        return Resource.notFound(Map.of("message", "Shop not found", "shopId", shopId));
    }

    static <T> Resource<T> shopNotFound(List<Integer> shopIds) {
        return Resource.refused(400, Map.of("message", "Shop not found", "shopIds", shopIds));
    }
}
