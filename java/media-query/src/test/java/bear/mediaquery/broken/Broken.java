package bear.mediaquery.broken;

import bear.mediaquery.DbQuery;
import bear.mediaquery.Pages;
import java.util.List;

public interface Broken {
    @DbQuery("missing")
    void missing();

    @DbQuery("task_item")
    List<Integer> typo(int taskId);

    @DbQuery("task_count")
    Pages<Integer> pages();

    void plain();
}
