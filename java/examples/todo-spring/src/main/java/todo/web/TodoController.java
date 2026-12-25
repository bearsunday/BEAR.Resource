package todo.web;

import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.jspecify.annotations.Nullable;
import todo.domain.Todo;
import todo.service.TodoService;

@RestController
class TodoController {
    private final TodoService service;

    TodoController(TodoService service) {
        this.service = service;
    }

    @GetMapping("/todos")
    TodoListResponse list(
            @RequestParam int listId,
            @RequestParam(required = false) @Nullable Boolean done,
            @RequestParam(defaultValue = "1") int page) {
        return TodoListResponse.of(service.getList(listId), service.getTodos(listId, done, page));
    }

    @GetMapping("/todo")
    Todo get(@RequestParam String todoId) {
        return service.getTodo(todoId);
    }

    @PutMapping("/todo-complete")
    ResponseEntity<Void> complete(@RequestParam String todoId) {
        service.complete(todoId);

        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(URI.create("/todo?todoId=" + todoId)).build();
    }
}
