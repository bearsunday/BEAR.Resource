package bear.mediaquery.faked;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("fake")
class FakeClocks implements Clocks {
    @Override
    public int count() {
        return 7;
    }
}
