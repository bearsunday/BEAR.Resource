package sales.resource.app;

import bear.resource.Resource;
import java.util.Map;
import sales.domain.SalesImport;
import sales.domain.UploadRefusal;

/** Why a request was refused, in the words the manager reads. */
final class Problems {
    private Problems() {
    }

    static <T> Resource<T> fileRefused(UploadRefusal reason) {
        return Resource.refused(400, Map.of("message", reason.message(), "reason", reason));
    }

    static <T> Resource<T> importNotFound(String importId) {
        return Resource.notFound(Map.of("message", "その取り込みは見つかりません", "importId", importId));
    }

    static <T> Resource<T> importNotFinished(SalesImport stands) {
        return Resource.conflict(Map.of(
                "message", "取り込みが終わっていないので、取り消せません",
                "importId", stands.importId(),
                "importStatus", stands.importStatus()));
    }

    static <T> Resource<T> monthNotFound(String month) {
        return Resource.notFound(Map.of("message", "その月の売上は見つかりません", "month", month));
    }
}
