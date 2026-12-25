package todo.domain;

import bear.mediaquery.DbQuery;
import java.util.List;
import java.util.Optional;

public interface ListQuery {
    @DbQuery("list_item")
    Optional<TodoList> item(int listId);

    @DbQuery("list_by_name")
    Optional<TodoList> byName(String listName);

    @DbQuery("list_list")
    List<TodoList> list();
}
