# BEAR for Spring（試作）

Spring の開発者が、Spring を離れずに BEAR の考え方で作れるかを確かめる試作です。BEAR.Resource の移植ではありません。

題材は [BEAR.Kata の ToDo](https://github.com/bearsunday/BEAR.Kata/tree/1.x/examples/apps/todo) です。PHP 版のストーリーの行（17 件）を、PHP 版の golden と JSON Schema で判定します。

```java
@ResourceUri("app://self/todo")
class TodoResource {
    private final TodoQuery todos;

    TodoResource(TodoQuery todos) {
        this.todos = todos;
    }

    @Link(rel = "goTodoList", href = "app://self/todos{?listId}")
    @Link(rel = "doCompleteTodo", href = "app://self/todo-complete{?todoId}", method = PUT)
    @JsonSchema("todo.json")
    Resource<Todo> onGet(String todoId) {
        return todos.item(todoId).map(Resource::ok).orElseGet(() -> Problems.todoNotFound(todoId));
    }
}
```

書き方は [`kata.md`](kata.md) にあります。

## 動かす

JDK 21、Maven、PHP 8.2 以上と Composer が要ります。PHP は golden の木を描く `stree` にだけ使います。

```bash
composer install -d tools/stree
mvn verify
java -jar examples/todo-bear/target/todo-bear-0.1.0-SNAPSHOT.jar --spring.datasource.url=jdbc:sqlite:todo.sqlite3
```

`http://localhost:8080/lists` で画面が開きます。`--bear.resource.http=app` を付けると、画面の代わりに HAL の API が出ます。

日本語のファイル名を持つアプリをビルドするときは、`LC_ALL=C.UTF-8` のような UTF-8 のロケールが要ります。無いと、Maven がそのファイルを黙って写しません。

## 構成

| ディレクトリ | 中身 |
|---|---|
| `core` | リソース、リンク、`@Embed`、クライアント。Spring に依存しない |
| `spring-boot-starter` | `@ResourceUri` のクラスを Bean にし、起動時にリンクを検査する。HAL、Thymeleaf の画面、JSON Schema、ファイルの受け渡し |
| `media-query` | インターフェイスと SQL ファイルを結ぶ（[Ray.MediaQuery](https://github.com/ray-di/Ray.MediaQuery) の考え方） |
| `story` | ストーリーを、リソース、HAL、HTML のどれかでたどり、終わりの状態を確かめる。リソースでは、通った道も golden と比べる |
| `examples/todo-domain` | エンティティ、Query と Command、SQL、Fake |
| `examples/todo-bear` | 全ストーリーを、app と page のリソースで書いたもの |
| `examples/todo-spring` | ストーリー 1 本を Controller と Service で書いたもの（比較用） |

## 決めたこと

- **正解を変えない。** `kata/` の SQL、Fake データ、JSON Schema、golden は BEAR.Kata `ff66382` の写しで、`stories.json` は `Stories.php` から `tools/export-stories.php` で書き出した。一致しなければ Java を直す。
- **合成は PHP 版の結果と比べる。** `@Embed`、`new`、`crawl` の期待値（`conformance.json`）は、BEAR.Resource 自身のテスト用リソースを `tools/export-conformance.php` で実行して書き出した。
- **失敗は `body` と別に持つ。** 404 の本文は `T` ではないので、`Resource<T>` の `problem` に置く。
- **合わせた状態も `body` と別に持つ。** `@Embed` の結果は `body` の型に混ぜず、横に置く。描くときに `_embedded` や `${author.name}` になる。
- **アプリのクライアントは GET のリンクだけをたどる。** URI だけで書き込みは起きない。リンクの `method` と 201・303 の `Location` に従うのは、ストーリーを実行するクライアントだけである。
- **`@Embed` は、既定では呼び出したスレッドで順に読む。** トランザクションやログイン中のユーザーのように、スレッドに結び付いた状態を保つため。
- **つながりは起動時に検査する。** リンクと `@Embed` の行き先、引数の名前、SQL ファイルとその `:name` が合わなければ起動しない。

## PHP 版との違い

- `crawl` の DataLoader は無い。同じ URI を 1 回にまとめるだけである。
- SQL ファイルに文が複数あっても、トランザクションにはならない。要るときは `@Transactional` を付ける。
- `@Pager` は `LIMIT` と `OFFSET` を持つデータベースだけで動く。
