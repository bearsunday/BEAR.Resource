package todo.domain;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** The Fake data of BEAR.Kata: the memory and the database both start from it. */
@Component
class FakeData {
    private final JsonMapper json = JsonMapper.shared();

    List<TodoList> lists() {
        return load("kata/fake/list.jsonl", TodoList.class);
    }

    List<Todo> todos() {
        return load("kata/fake/todo.jsonl", Todo.class);
    }

    private <T> List<T> load(String path, Class<T> type) {
        return text(path).lines().map(line -> json.readValue(line, type)).toList();
    }

    static String text(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
