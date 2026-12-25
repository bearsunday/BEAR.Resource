# BEAR.Resource for Java（試作）

Spring の開発者が、Spring を離れずに BEAR の考え方で作れるかを確かめる試作です。BEAR.Resource の移植ではありません。

題材は [BEAR.Kata の ToDo](https://github.com/bearsunday/BEAR.Kata/tree/1.x/examples/apps/todo) のストーリー 1 本、「終わった ToDo に印を付けたい」です。PHP 版のストーリーの行（3 件）を、PHP 版の golden と JSON Schema で判定します。

```java
@ResourceUri("app://self/todo")
class TodoResource {
    private final Todos todos;

    TodoResource(Todos todos) {
        this.todos = todos;
    }

    @Link(rel = "goTodoList", href = "app://self/todos{?listId}")
    @Link(rel = "doCompleteTodo", href = "app://self/todo-complete{?todoId}", method = PUT)
    Resource<Todo> onGet(String todoId) {
        return todos.todo(todoId)
                .map(Resource::ok)
                .orElseGet(() -> Resource.notFound(Map.of("message", "Todo not found", "todoId", todoId)));
    }
}
```

## 動かす

JDK 21、Maven、PHP 8.2 以上と Composer が要ります。PHP は golden の木を描く `stree` にだけ使います。

```bash
composer install -d tools/stree
mvn verify
java -jar examples/todo-bear/target/todo-bear-0.1.0-SNAPSHOT.jar --spring.datasource.url=jdbc:sqlite:todo.sqlite3
curl 'localhost:8080/todos?listId=1'
```

## 構成

| ディレクトリ | 中身 |
|---|---|
| `core` | リソース、リンク、クライアント。Spring に依存しない |
| `spring-boot-starter` | `@ResourceUri` のクラスを Bean にし、起動時にリンクを検査する。`bear.resource.http=true` で HAL として HTTP に出す |
| `story` | ストーリーを実行し、記録を golden と比べる |
| `examples/todo-domain` | 2 つのアプリが共有するデータと SQL |
| `examples/todo-bear` | ストーリーをリソースで書いたもの |
| `examples/todo-spring` | 同じものを Controller と Service で書いたもの（比較用） |

## 決めたこと

- **正解を変えない。** `kata/` の SQL、Fake データ、JSON Schema、golden は BEAR.Kata `ff66382` の写しで、`stories.json` は `Stories.php` から `tools/export-stories.php` で書き出した。一致しなければ Java を直す。
- **失敗は `body` と別に持つ。** 404 の本文は `T` ではないので、`Resource<T>` の `problem` に置く。
- **アプリのクライアントは GET のリンクだけをたどる。** URI だけで書き込みは起きない。リンクの `method` と 303 の `Location` に従うのは、ストーリーを実行するクライアントだけである。
- **リンクは起動時に検査する。** 行き先のリソース、メソッド、引数の名前が無ければ起動しない。

## まだ無いもの

このストーリーが使わないので、`@Embed`、`new` と `crawl` のリンク、201 の `Location`、HTML のページは作っていない。
