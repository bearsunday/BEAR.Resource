package sales.resource.app;

import bear.resource.Resource;
import bear.resource.spring.OversizedUpload;
import org.springframework.stereotype.Component;
import sales.domain.UploadRefusal;

/** Refuses a file too large to reach {@link ImportListResource} as that refuses one over its own limit. */
@Component
class TooLargeFile implements OversizedUpload {
    @Override
    public Resource<?> refuse() {
        return Problems.fileRefused(UploadRefusal.TOO_LARGE);
    }
}
