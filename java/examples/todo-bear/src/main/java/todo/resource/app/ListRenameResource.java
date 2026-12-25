package todo.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import todo.domain.ListCommand;
import todo.domain.ListQuery;

@ResourceUri("app://self/list-rename")
class ListRenameResource {
    private final ListQuery lists;
    private final ListCommand command;

    ListRenameResource(ListQuery lists, ListCommand command) {
        this.lists = lists;
        this.command = command;
    }

    @JsonSchema(params = "list_update.json")
    Resource<Void> onPut(int listId, String listName) {
        if (lists.item(listId).isEmpty()) {
            return Problems.listNotFound(listId);
        }

        if (lists.byName(listName).filter(list -> list.listId() != listId).isPresent()) {
            return Problems.listNameIsUsed(listName);
        }

        command.update(listId, listName);

        return Resource.seeOther("/todos?listId=" + listId);
    }
}
