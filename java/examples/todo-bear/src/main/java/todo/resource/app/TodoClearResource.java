package todo.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import todo.domain.ListQuery;
import todo.domain.TodoCommand;

@ResourceUri("app://self/todo-clear")
class TodoClearResource {
    private final ListQuery lists;
    private final TodoCommand command;

    TodoClearResource(ListQuery lists, TodoCommand command) {
        this.lists = lists;
        this.command = command;
    }

    Resource<Void> onDelete(int listId) {
        if (lists.item(listId).isEmpty()) {
            return Problems.listNotFound(listId);
        }

        command.clear(listId);

        return Resource.seeOther("/todos?listId=" + listId);
    }
}
