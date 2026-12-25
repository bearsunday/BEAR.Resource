# チュートリアル: 終わった ToDo に印を付ける

Spring Boot の空のプロジェクトから始めて、ストーリー 1 本を BEAR for Spring で作ります。終わりには、リソース、リンク、SQL、画面、ストーリーのテストが動きます。BEAR の知識は要りません。

JDK 21 と Maven を使います。BEAR for Spring はまだ公開リポジトリに無いので、最初にこのディレクトリ（`java/`）で手元に入れます。

```bash
mvn install -DskipTests -pl core,spring-boot-starter,media-query,story -am
```

以降のファイル名は、これから作るプロジェクトの中の場所です。

## 1. ストーリー

> 利用者は、ToDo の一覧から 1 件を開き、終わった印を付ける。

決まりは 2 つです。

- 印を付けると、付けた時刻が残る。
- 印の付いた ToDo にもう一度付けても、最初の時刻のまま変わらない。

## 2. 状態と遷移

コードの前に、利用者が見るもの（状態）と、そこでできること（遷移）を書き出します。

| 状態 | そこからの遷移 | 行き先 |
|---|---|---|
| ToDo の一覧 | `goTodo` 1 件を開く | ToDo |
| ToDo | `goTodoList` 一覧に戻る | ToDo の一覧 |
| ToDo | `doCompleteTodo` 終わった印を付ける | ToDo（印が付いている） |

見るだけの遷移は `go`、状態を変える遷移は `do` で始めます。この名前を、リンクにも、画面にも、テストにもそのまま使います。

ストーリーは「一覧 → `goTodo` → `doCompleteTodo`」という道になりました。4 章で、この道をテストにします。

## 3. リソース

状態ひとつを、URI を持つクラスひとつにします。これがリソースです。一覧は `app://self/todos`、ToDo は `app://self/todo` とします。

空のディレクトリに、次のファイルを置きます。

`pom.xml`

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.2.1</version>
    <relativePath/>
  </parent>
  <groupId>com.example</groupId>
  <artifactId>todo</artifactId>
  <version>1.0</version>
  <properties>
    <java.version>21</java.version>
    <bear.version>0.1.0-SNAPSHOT</bear.version>
  </properties>
  <dependencies>
    <dependency><groupId>io.github.bearsunday</groupId><artifactId>bear-resource-spring-boot-starter</artifactId><version>${bear.version}</version></dependency>
    <dependency><groupId>io.github.bearsunday</groupId><artifactId>bear-resource-story</artifactId><version>${bear.version}</version><scope>test</scope></dependency>
    <dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-webmvc-test</artifactId><scope>test</scope></dependency>
  </dependencies>
  <build><plugins><plugin><groupId>org.springframework.boot</groupId><artifactId>spring-boot-maven-plugin</artifactId></plugin></plugins></build>
</project>
```

`src/main/resources/application.properties`

```properties
bear.resource.http=app
```

`app://` のリソースを HTTP に出す設定です。`app://self/todos` は `/todos` で開けます。

`src/main/java/todo/TodoApplication.java`

```java
package todo;

import java.time.Clock;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class TodoApplication {
    public static void main(String[] args) {
        SpringApplication.run(TodoApplication.class, args);
    }

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
```

次はデータです。読むインターフェイスと書くインターフェイスを分けます。SQL は 5 章で書くので、それまではメモリに置いた Fake を使います。

`src/main/java/todo/domain/Todo.java`

```java
package todo.domain;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

public record Todo(String todoId, String title, @Nullable Instant completedAt) {
    @JsonProperty
    public boolean done() {
        return completedAt != null;
    }
}
```

`src/main/java/todo/domain/TodoQuery.java`

```java
package todo.domain;

import java.util.List;
import java.util.Optional;

public interface TodoQuery {
    List<Todo> list();

    Optional<Todo> item(String todoId);
}
```

`src/main/java/todo/domain/TodoCommand.java`

```java
package todo.domain;

import java.time.Instant;

public interface TodoCommand {
    /** Changes nothing when the todo is already done. */
    void complete(String todoId, Instant completedAt);
}
```

`src/main/java/todo/domain/FakeTodos.java`

```java
package todo.domain;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import org.springframework.stereotype.Component;

@Component
class FakeTodos implements TodoQuery, TodoCommand {
    private final Map<String, Todo> todos = new TreeMap<>(Map.of(
            "1", new Todo("1", "Send the estimate", null),
            "2", new Todo("2", "Write the weekly report", null),
            "3", new Todo("3", "Check the invoice", Instant.parse("2026-01-10T09:00:00Z"))));

    @Override
    public List<Todo> list() {
        return List.copyOf(todos.values());
    }

    @Override
    public Optional<Todo> item(String todoId) {
        return Optional.ofNullable(todos.get(todoId));
    }

    @Override
    public void complete(String todoId, Instant completedAt) {
        todos.computeIfPresent(todoId, (id, todo) -> todo.done() ? todo : new Todo(id, todo.title(), completedAt));
    }
}
```

リソースを 2 つ書きます。GET には `onGet` が答えます。

`src/main/java/todo/resource/app/TodoListResource.java`

```java
package todo.resource.app;

import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import todo.domain.Todo;
import todo.domain.TodoQuery;

@ResourceUri("app://self/todos")
class TodoListResource {
    record TodoList(List<Todo> todos) {
    }

    private final TodoQuery todos;

    TodoListResource(TodoQuery todos) {
        this.todos = todos;
    }

    @Link(rel = "goTodo", href = "app://self/todo{?todoId}")
    Resource<TodoList> onGet() {
        return Resource.ok(new TodoList(todos.list()));
    }
}
```

`src/main/java/todo/resource/app/TodoResource.java`

```java
package todo.resource.app;

import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.Map;
import todo.domain.Todo;
import todo.domain.TodoQuery;

@ResourceUri("app://self/todo")
class TodoResource {
    private final TodoQuery todos;

    TodoResource(TodoQuery todos) {
        this.todos = todos;
    }

    @Link(rel = "goTodoList", href = "app://self/todos")
    Resource<Todo> onGet(String todoId) {
        return todos.item(todoId).map(Resource::ok)
                .orElseGet(() -> Resource.notFound(Map.of("message", "Todo not found", "todoId", todoId)));
    }
}
```

`@ResourceUri` を付けたクラスは Bean になります。`@Link` は 2 章の表の 1 行で、`rel` が遷移の名前、`href` が行き先です。`{?todoId}` は本文の `todoId` で埋まります。一覧の本文のように `todoId` が 1 つに決まらないときは、たどる側が渡します。

**動かす。** `mvn spring-boot:run` で起動し、別の端末で開きます。

```bash
curl 'http://localhost:8080/todo?todoId=1'
```

```json
{"todoId":"1","title":"Send the estimate","completedAt":null,"done":false,"_links":{"self":{"href":"/todo?todoId=1"},"goTodoList":{"href":"/todos"}}}
```

本文と一緒に、次に行ける所が `_links` に出ます。見終わったら Ctrl+C で止めます。

## 4. リンクでたどるテスト

ストーリーの道を、そのまま URI に書きます。`#link=` の後ろが、利用者が進む順です。`?todoId=1` は、一覧から利用者が選んだものです。

`src/test/java/todo/StoryTest.java`

```java
package todo;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceObserver;
import bear.resource.ResourceRegistry;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import todo.domain.Todo;

@SpringBootTest
class StoryTest {
    @Autowired
    private ResourceRegistry registry;

    @Autowired
    private ResourceClient.Options options;

    private Todo follow(String uri) {
        var user = new ResourceClient(registry, options.declared(ResourceObserver.NONE));

        return (Todo) user.request(Method.GET, uri).content();
    }

    @Test
    void userMarksAFinishedTodoAsDone() {
        assertThat(follow("app://self/todos#link=self:goTodo?todoId=1,self:doCompleteTodo").done()).isTrue();
    }

    @Test
    void userMarksATodoThatIsAlreadyMarked() {
        assertThat(follow("app://self/todos#link=self:goTodo?todoId=3,self:doCompleteTodo").completedAt())
                .isEqualTo(Instant.parse("2026-01-10T09:00:00Z"));
    }
}
```

ふだんの `ResourceClient` は GET のリンクしかたどりません。`options.declared(…)` で作ると、利用者と同じように、書き込みのリンクもたどります。

**動かす。** `mvn test` は 2 件とも失敗します。ToDo に `doCompleteTodo` がまだ無いからです。

```
[ERROR]   StoryTest.userMarksAFinishedTodoAsDone:31->follow:26 » Link GET app://self/todo?todoId=1 has no link rel:doCompleteTodo. It has [goTodoList]
[ERROR]   StoryTest.userMarksATodoThatIsAlreadyMarked:36->follow:26 » Link GET app://self/todo?todoId=3 has no link rel:doCompleteTodo. It has [goTodoList]
[ERROR] Tests run: 2, Failures: 0, Errors: 2, Skipped: 0
```

その遷移を作ります。まず `TodoResource` の `onGet` にリンクを足します。

```java
    @Link(rel = "goTodoList", href = "app://self/todos")
    @Link(rel = "doCompleteTodo", href = "app://self/todo-complete{?todoId}", method = Method.PUT)
    Resource<Todo> onGet(String todoId) {
```

import に `bear.resource.Method` を足します。次に、行き先のリソースを書きます。

`src/main/java/todo/resource/app/TodoCompleteResource.java`

```java
package todo.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.Clock;
import java.util.Map;
import todo.domain.TodoCommand;
import todo.domain.TodoQuery;

@ResourceUri("app://self/todo-complete")
class TodoCompleteResource {
    private final TodoQuery todos;
    private final TodoCommand command;
    private final Clock clock;

    TodoCompleteResource(TodoQuery todos, TodoCommand command, Clock clock) {
        this.todos = todos;
        this.command = command;
        this.clock = clock;
    }

    Resource<Void> onPut(String todoId) {
        if (todos.item(todoId).isEmpty()) {
            return Resource.notFound(Map.of("message", "Todo not found", "todoId", todoId));
        }

        command.complete(todoId, clock.instant());

        return Resource.seeOther("/todo?todoId=" + todoId);
    }
}
```

書き込みは、結果を見られる場所を 303 と `Location` で答えます。テストのクライアントはそこを GET し、印の付いた ToDo に着きます。

**動かす。** `mvn test` が通ります。

```
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
```

Controller と Service で書くと、`TodoController`、`TodoService`、見つからないときの例外になります（[`examples/todo-spring`](examples/todo-spring)）。GET と PUT がすることは同じです。違うのは、ToDo から印を付けられることが、コードに書いてあるかどうかです。Controller では、2 つのメソッドのつながりは、呼ぶ側が URL を組み立てるときに決まります。ここではリンクとして書いてあり、起動時に行き先が検査され、テストも画面も同じ名前でたどります。

## 5. SQL

インターフェイスのメソッドと SQL ファイルを、名前で結びます。実装クラスは書きません。`pom.xml` の `<dependencies>` に足します。

```xml
    <dependency><groupId>io.github.bearsunday</groupId><artifactId>bear-media-query</artifactId><version>${bear.version}</version></dependency>
    <dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-jdbc</artifactId></dependency>
    <dependency><groupId>org.xerial</groupId><artifactId>sqlite-jdbc</artifactId></dependency>
```

`application.properties` に足します。

```properties
spring.datasource.url=jdbc:sqlite:target/todo.sqlite3
spring.sql.init.mode=always
```

`src/main/resources/schema.sql`

```sql
DROP TABLE IF EXISTS todos;
CREATE TABLE todos (todo_id VARCHAR(36) PRIMARY KEY, title VARCHAR(100) NOT NULL, completed_at DATETIME);
```

`src/main/resources/data.sql`

```sql
INSERT INTO todos VALUES
    ('1', 'Send the estimate', NULL),
    ('2', 'Write the weekly report', NULL),
    ('3', 'Check the invoice', '2026-01-10 09:00:00');
```

この 2 つは Spring Boot が起動のたびに実行し、データは最初に戻ります。

`src/main/resources/sql/todo_list.sql`

```sql
SELECT todo_id, title, completed_at FROM todos ORDER BY todo_id
```

`src/main/resources/sql/todo_item.sql`

```sql
SELECT todo_id, title, completed_at FROM todos WHERE todo_id = :todoId
```

`src/main/resources/sql/todo_complete.sql`

```sql
UPDATE todos SET completed_at = :completedAt WHERE todo_id = :todoId AND completed_at IS NULL
```

「最初の時刻のまま変わらない」という決まりは、`completed_at IS NULL` が守ります。

`TodoQuery` と `TodoCommand` の 3 つのメソッドに、SQL ファイルの名前を付けます。どちらのファイルも、import に `bear.mediaquery.DbQuery` を足します。

```java
    @DbQuery("todo_list")
    List<Todo> list();

    @DbQuery("todo_item")
    Optional<Todo> item(String todoId);

    @DbQuery("todo_complete")
    void complete(String todoId, Instant completedAt);
```

SQL の `:todoId` には引数の `todoId` が入り、列 `completed_at` は `Todo` の `completedAt` に入ります。

最後に、`FakeTodos` を `fake` プロファイルのときだけ使うようにします。import に `org.springframework.context.annotation.Profile` を足します。

```java
@Component
@Profile("fake")
class FakeTodos implements TodoQuery, TodoCommand {
```

これで `StoryTest` は SQL で動きます。同じストーリーを Fake でも動かすクラスを足します。

`src/test/java/todo/StoryOnFakeTest.java`

```java
package todo;

import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("fake")
class StoryOnFakeTest extends StoryTest {
}
```

**動かす。** `mvn test` で、同じ 2 件が SQL と Fake の両方で通ります。リソースは 1 行も変えていません。

```
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0
```

## 6. 画面

画面もリソースで、URI は `page://self/…` です。`pom.xml` の `<dependencies>` に足します。

```xml
    <dependency><groupId>org.springframework.boot</groupId><artifactId>spring-boot-starter-thymeleaf</artifactId></dependency>
```

`application.properties` の `bear.resource.http` を書き換えて、API の代わりに画面を出します。

```properties
bear.resource.http=page
```

`src/main/java/todo/resource/page/TodoListPage.java`

```java
package todo.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/todos")
class TodoListPage {
    @Embed(rel = Embed.SELF, src = "app://self/todos")
    Resource<Void> onGet() {
        return Resource.empty();
    }
}
```

`src/main/java/todo/resource/page/TodoPage.java`

```java
package todo.resource.page;

import bear.resource.Embed;
import bear.resource.Resource;
import bear.resource.ResourceUri;

@ResourceUri("page://self/todo")
class TodoPage {
    @Embed(rel = Embed.SELF, src = "app://self/todo{?todoId}")
    Resource<Void> onGet(String todoId) {
        return Resource.empty();
    }
}
```

`@Embed(rel = Embed.SELF, …)` は、`app` のリソースの状態を、そのままページの状態にします。決まりは `app` にあるので、ページには書きません。

HTML のフォームは PUT を送れないので、POST を受けて `app` に渡すページを作ります。

`src/main/java/todo/resource/page/TodoCompletePage.java`

```java
package todo.resource.page;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

@ResourceUri("page://self/todo-complete")
class TodoCompletePage {
    private final ResourceClient client;

    TodoCompletePage(ResourceClient client) {
        this.client = client;
    }

    Resource<Object> onPost(String todoId) {
        var app = client.request(Method.PUT, "app://self/todo-complete", Map.of("todoId", todoId));
        var location = app.resource().location();

        return location != null ? Resource.seeOther(location) : Resource.refused(app.code(), app.content());
    }
}
```

テンプレートは、ページの URI と同じ名前で置きます。値は API の本文と同じ名前で見えます。リンクとフォームの `class` には、遷移の名前を書きます。

`src/main/resources/templates/page/todos.html`

```html
<!DOCTYPE html>
<meta charset="UTF-8"><title>ToDo</title>
<h1>ToDo</h1>
<ul>
  <li th:each="todo : ${todos}">
    <a th:href="@{/todo(todoId=${todo.todoId})}" class="goTodo" th:text="${todo.title}">Send the estimate</a>
    <span th:if="${todo.done}">終わり</span>
  </li>
</ul>
```

`src/main/resources/templates/page/todo.html`

```html
<!DOCTYPE html>
<meta charset="UTF-8"><title>ToDo</title>
<h1 th:text="${title}">Send the estimate</h1>
<p th:if="${done}">終わり <time th:text="${completedAt}">2026-01-10T09:00:00Z</time></p>
<form th:unless="${done}" method="post" th:action="@{/todo-complete}" class="doCompleteTodo">
  <input type="hidden" name="todoId" th:value="${todoId}">
  <button type="submit">終わった</button>
</form>
<a th:href="@{/todos}" class="goTodoList">一覧に戻る</a>
```

`src/main/resources/templates/problem.html`

```html
<!DOCTYPE html>
<meta charset="UTF-8"><title>ToDo</title>
<p th:text="${message}">Todo not found</p>
<a th:href="@{/todos}" class="goTodoList">一覧に戻る</a>
```

`problem.html` は、リソースが断ったとき（ここでは 404）の画面です。

**動かす。** `mvn spring-boot:run` で起動し、ブラウザで <http://localhost:8080/todos> を開きます。「Send the estimate」を開いて「終わった」を押すと、ボタンが消え、「終わり」と時刻（UTC）が出ます。一覧に戻ると、その行にも「終わり」が付いています。

ストーリーのテストも、画面でたどります。`HttpStoryRunner` は、`class` に遷移の名前があるリンクとフォームを HTML から探して進みます。

`src/test/java/todo/PageStoryTest.java`

```java
package todo;

import static org.assertj.core.api.Assertions.assertThat;

import bear.resource.story.HttpStoryRunner;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class PageStoryTest {
    @LocalServerPort
    private int port;

    @Test
    void userMarksAFinishedTodoAsDone() {
        var user = new HttpStoryRunner(URI.create("http://localhost:" + port), Map.of("Accept", "text/html"));
        var end = user.follow("app://self/todos#link=self:goTodo?todoId=1,self:doCompleteTodo");

        assertThat(end.path()).isEqualTo("/todo");
        assertThat(end.view()).contains("終わり").doesNotContain("doCompleteTodo");
    }
}
```

**動かす。** `mvn test` で 5 件が通ります。

```
[INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
```

2 章で書いた道が、リソースでも画面でも、同じ 1 行のテストになりました。

次に作るときは、[`kata.md`](kata.md) に書き方がまとまっています。全部のストーリーを作った ToDo は [`examples/todo-bear`](examples/todo-bear) にあります。
