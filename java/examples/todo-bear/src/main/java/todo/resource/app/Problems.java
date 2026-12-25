package todo.resource.app;

import bear.resource.Resource;
import java.util.Map;

/** Why a request was refused. */
final class Problems {
    private Problems() {
    }

    static <T> Resource<T> listNotFound(int listId) {
        return Resource.notFound(Map.of("message", "List not found", "listId", listId));
    }

    static <T> Resource<T> listNameIsUsed(String listName) {
        return Resource.conflict(Map.of("message", "List name is already used", "listName", listName));
    }

    static <T> Resource<T> todoNotFound(String todoId) {
        return Resource.notFound(Map.of("message", "Todo not found", "todoId", todoId));
    }
}
