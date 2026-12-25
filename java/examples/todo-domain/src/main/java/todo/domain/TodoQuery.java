package todo.domain;

import bear.mediaquery.DbQuery;
import bear.mediaquery.Pager;
import bear.mediaquery.Pages;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface TodoQuery {
    @DbQuery(value = "todo_item", factory = TodoFactory.class)
    Optional<Todo> item(String todoId);

    /**
     * Open todos first, then by due date with no due date last.
     *
     * @param done only the todos that are done, or only those that are not; both when null
     */
    @DbQuery(value = "todo_list", factory = TodoFactory.class)
    @Pager(20)
    Pages<Todo> list(int listId, @Nullable Boolean done);
}
