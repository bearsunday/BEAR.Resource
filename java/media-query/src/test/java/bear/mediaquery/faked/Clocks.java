package bear.mediaquery.faked;

import bear.mediaquery.DbQuery;

public interface Clocks {
    /** There is no such SQL, which a Fake does not need. */
    @DbQuery("not_written_yet")
    int count();
}
