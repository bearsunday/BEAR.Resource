# bear-media-query（試作）

インターフェイスのメソッドと SQL ファイルを結ぶ。[Ray.MediaQuery](https://github.com/ray-di/Ray.MediaQuery) の考え方を、Spring の `JdbcClient` の上に置いたものです。

```java
public interface TodoQuery {
    @DbQuery("todo_item")                 // sql/todo_item.sql
    Optional<Todo> item(String todoId);   // SQL の :todoId

    @DbQuery("todo_list")
    @Pager(20)
    Pages<Todo> list(int listId, @Nullable Boolean done);
}

public interface TodoCommand {
    @DbQuery("todo_complete")
    int complete(String todoId, Instant completedAt);   // 変わった行数
}
```

実装は書きません。同じインターフェイスを実装した Bean（Fake など）があれば、そちらが使われます。`bear-resource` には依存しないので、普通の Spring Boot のアプリでも使えます。

## ほかの道具と比べて

| | SQL の場所 | 向いているところ | この module との違い |
|---|---|---|---|
| `JdbcClient` | Java の文字列 | 依存を増やさない、その場で SQL を組み立てる | これを包んだもの。加わるのは、SQL とインターフェイスの分離と、起動時の検査 |
| Spring Data JDBC | 書かない（要るときは `@Query`） | 集約を丸ごと保存して読む、CRUD | 集約もリポジトリも `save` も無い。`INSERT` も自分で書く |
| MyBatis | XML かアノテーション | 条件で変わる SQL、入れ子の結果、長い実績 | 動的 SQL、入れ子の結果、プラグインは無い。SQL はそのまま DB のツールで開けるファイル |

**選ぶ理由は 2 つです。** SQL をただの SQL として読み書きし、レビューできること。つながりの間違いで、アプリが起動しないこと。どちらも要らなければ、`JdbcClient` で十分です。検索条件の組み合わせが多いなら MyBatis や jOOQ のほうが向いています。

## 戻り値

| 型 | 意味 |
|---|---|
| `Optional<T>`、`@Nullable T` | 1 行か、無い。2 行以上は例外。`T` が 1 列の値のとき、NULL と「行が無い」は区別しない |
| `T`（`int`、`boolean` など） | 1 行。無い、または NULL なら例外 |
| `List<T>`、`Pages<T>` | 全部の行、1 ページずつ。値の NULL は `null` のまま入る |
| `void`、`int`（書き込み） | `int` は最後の文が変えた行数 |

`T` は record（列 `due_date` が component `dueDate`）か、1 列の値です。形が違うときは `RowFactory<Row, T>` を書きます。

**書き込みの `int` が 0 なら、どの文も行を変えていません。** 文が複数あって、最後の文が 0 行なのに前の文が書いていたら、例外にします。0 を見て断る呼び出し側が、書いたのに断らないためです。前の文にも、最後の文と同じ条件を書いてください（例: [`request_delete.sql`](../examples/approval/src/main/resources/sql/request_delete.sql)）。文をまとめて取り消すのは、呼び出し側の `@Transactional` です。

## 時刻

- `Instant` は時点。`yyyy-MM-dd HH:mm:ss` の UTC で書き、タイムゾーンの無い列は UTC として読む。
- `LocalDateTime` は、時計の表示。列の値をそのまま読み書きする。タイムゾーンの付いた文字列は、落とさずに例外にする。
- **どちらも、書くときに秒より下を捨てます。** 要るときは `String` で受け渡します。
- いつ起きたかは `Instant`、現地の予定（「10 時開店」）は `LocalDateTime`。迷ったら `Instant`。

## いつ見つかるか

| 起動時 | 呼んだとき |
|---|---|
| SQL ファイルが無い。`:name` と引数が合わない | component に合う列が無い、または 2 つある（行が 0 件でも） |
| 読むメソッドに書く文、書くメソッドに `SELECT` や `RETURNING` | 小数を `int` で受けた、範囲を超えた、NULL を `int` で受けた、BLOB を `String` で受けた |
| `T` が record でも値でもない。factory の作る型が違う | 1 行のはずが 2 行以上 |
| `@Pager` の SQL に `LIMIT` がある、`ORDER BY` が無い | 2 つ目以降の文だけが 0 行だった |

起動時には DB に問い合わせません。列の名前と型、SQL の文法の間違いは、テストで 1 度呼ぶまで分かりません。

小数の検査は値を見ます。`AVG` を `int` で受けると、割り切れる間は通り、2.5 になったときに例外になります。`BigDecimal` か `double` で受けてください。

## できないこと

- **動的 SQL は無い。** 任意の条件は `(:done IS NULL OR done = :done)` と書く。並び順の切り替えは、メソッドを分ける。
- 自動採番の値を返すしくみは無い。`RETURNING` のある DB ではそれを読み、無ければ ID をアプリで作る。
- バッチ更新、ストリーム、複数の DataSource は無い。空の `List` を `IN (:ids)` に渡したときの動きは DB による。
- `@Pager` は `LIMIT … OFFSET …` を後ろに足すので、それを持たない DB では動かない。1 ページに SQL を 2 つ（件数と行）出す。
- SQL を読むのは簡単な字句解析です。引用符の中の `\'`（`''` と書く）、`$$ … $$`、入れ子のコメントは起動時に断る。`#` のコメントは行の先頭だけ。`BEGIN … END` の中の `;` でも文を分けるので、トリガーなどの定義は書けない。
- 列の別名などに引用符なしで `returning` を使った書き込みは、行を返す文と間違える。

## 確かめたデータベース

SQLite と、H2 の標準、PostgreSQL、MySQL の各モードで、同じテストが通ります。**PostgreSQL と MySQL の本物では試していません。** H2 のモードは文法の一部をまねるだけで、型の厳しさまでは同じになりません。

`Instant` と `LocalDate` は文字列、`Boolean` は 1 か 0 で渡します。SQLite と H2 は列の型に変えますが、PostgreSQL は `timestamp` や `boolean` の列に、そのままでは受け付けないはずです（`CAST(:doneAt AS timestamp)` か、接続の `stringtype=unspecified` が要る見込み）。

## 設定

`bear.media-query.sql-dir`（既定は `sql/`）と、`bear.media-query.packages`（`@SpringBootApplication` の下のほかに探すパッケージ）。引数の名前を使うので、`-parameters` 付きでコンパイルします（Spring Boot の Maven と Gradle の設定では付いています）。
