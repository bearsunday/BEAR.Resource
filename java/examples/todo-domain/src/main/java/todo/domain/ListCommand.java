package todo.domain;

import bear.mediaquery.DbQuery;

public interface ListCommand {
    @DbQuery("list_add")
    void add(String listName);

    @DbQuery("list_update")
    void update(int listId, String listName);

    /** Deletes the todos of the list too. */
    @DbQuery("list_delete")
    void delete(int listId);
}
