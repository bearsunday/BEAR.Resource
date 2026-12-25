package bear.mediaquery.broken;

import bear.mediaquery.DbQuery;
import bear.mediaquery.Pager;
import bear.mediaquery.Pages;
import bear.mediaquery.RowFactory;
import bear.mediaquery.app.Tasks.Task;
import java.util.List;
import java.util.stream.Stream;

public interface Broken {
    @DbQuery("missing")
    void missing();

    @DbQuery("task_item")
    List<Integer> typo(int taskId);

    @DbQuery("task_count")
    Pages<Integer> pages();

    void plain();

    @DbQuery("task_latest")
    @Pager(2)
    Pages<Task> limited();

    @DbQuery("task_item_unordered")
    @Pager(0)
    Pages<Task> unordered();

    @DbQuery("task_count")
    void unread();

    @DbQuery("task_count_after_write")
    int unreadFirst();

    @DbQuery("task_returning")
    void unreadReturning();

    @DbQuery("task_word_returning")
    List<Integer> wordReturning();

    @DbQuery("task_unclosed")
    List<Integer> unclosed();

    @DbQuery("task_count")
    Stream<Integer> stream();

    @DbQuery("task_count")
    @SuppressWarnings("rawtypes")
    List raw();

    @DbQuery("task_count")
    List<Listed> listed();

    @DbQuery(value = "task_count", factory = TextFactory.class)
    List<Integer> otherFactory();

    @DbQuery(value = "task_reset", factory = TextFactory.class)
    int unusedFactory();

    record Listed(List<String> names) {
    }

    record Row(int count) {
    }

    class TextFactory implements RowFactory<Row, String> {
        @Override
        public String create(Row row) {
            return "";
        }
    }
}
