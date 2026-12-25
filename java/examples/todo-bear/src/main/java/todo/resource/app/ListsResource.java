package todo.resource.app;

import static bear.resource.Method.POST;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import todo.domain.ListCommand;
import todo.domain.ListQuery;
import todo.domain.TodoList;

@ResourceUri("app://self/lists")
class ListsResource {
    record ListIndex(List<TodoList> lists) {
    }

    record ListRef(int listId, String listName) {
    }

    private final ListQuery lists;
    private final ListCommand command;

    ListsResource(ListQuery lists, ListCommand command) {
        this.lists = lists;
        this.command = command;
    }

    @Link(rel = "goTodoList", href = "app://self/todos{?listId}")
    @Link(rel = "doCreateList", href = "app://self/lists", method = POST)
    @JsonSchema("listIndex.json")
    Resource<ListIndex> onGet() {
        return Resource.ok(new ListIndex(lists.list()));
    }

    @JsonSchema(value = "list.json", params = "list_create.json")
    Resource<ListRef> onPost(String listName) {
        if (lists.byName(listName).isPresent()) {
            return Problems.listNameIsUsed(listName);
        }

        command.add(listName);
        var created = lists.byName(listName).orElseThrow();

        return Resource.created("/todos?listId=" + created.listId(), new ListRef(created.listId(), created.listName()));
    }
}
