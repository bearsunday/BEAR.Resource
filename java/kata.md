# BEAR for Spring の型（Kata）

Spring Boot のアプリを、BEAR の考え方で書くときの型です。例は、動いているアプリのものです。ToDo（[`todo-bear`](examples/todo-bear) と [`todo-domain`](examples/todo-domain)）、稟議（[`approval`](examples/approval)）、売上の取り込み（[`sales-import`](examples/sales-import)）の 3 つがあり、どれも PHP 版と同じ golden を通ります。

## 進め方

1. **ストーリーと決まりを読む。** 何ができて、何が断られるか。
2. **遷移を並べる。** ALPS の遷移の id（`goTodo`、`doCompleteTodo`）が、そのままリンクの rel になる。
3. **型を選んで実装する。** 遷移ひとつに、リソースのメソッドひとつ。
4. **ストーリーをたどって確かめる。** URI とリンクの列を実行し、終わりの状態と通った道を見る。

`pom.xml` に足すもの:

| 使うもの | 依存 |
|---|---|
| リソース、リンク、HAL、JSON Schema | `bear-resource-spring-boot-starter` |
| SQL ファイル | `bear-media-query`、`spring-boot-starter-jdbc` と JDBC ドライバー |
| 画面 | `spring-boot-starter-thymeleaf` |
| ログイン、CSRF | `spring-boot-starter-security` |
| キャッシュ | `bear-resource-cache` |
| ストーリーのテスト | `bear-resource-story`、`spring-boot-starter-webmvc-test`（どちらも test） |

置き場所は次のとおりです。

| 置き場所 | 中身 |
|---|---|
| `domain` | エンティティ、Query と Command のインターフェイス、行からエンティティを作る factory、Fake |
| `resource/app` | `app://self/…`。アプリの状態と遷移。決まりはここに書く |
| `resource/page` | `page://self/…`。app の状態を画面にし、フォームを app に渡す。決まりは書かない |
| `batch`、`security` など | リソースでない仕事。決まった時刻の処理、ログイン |
| `resources/<sql-dir>`、`json_schema`、`json_validate`、`templates` | SQL、応答と入力のスキーマ、画面 |

---

## 1. 状態を返す（GET）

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

- `onGet` などは、そのクラスに書く。親クラスから受け継いだものは読まず、起動時に断られる。
- クラスは package-private。`@ResourceUri` があれば Bean になる（`@Component` は要らない）。依存はコンストラクタで受ける。`onGet` などを `private` や `final` にすると、`@Transactional` や `@PreAuthorize` が効かないので、起動時に断られる。
- 本文は record。画面と API に出す項目だけを持つ。一覧の行のように項目が違えば、リソースの中に別の record を置く。JPA の `@Entity` は、本文の型に現れると起動時に断られる。Spring Data の `Page` のような、名前を読めない型は警告になる。
- `@ResourceUri` に `{id}` は書けない（起動時に断られる）。1 件は `app://self/todo` と `onGet(String todoId)`。
- **行ける遷移は、`@Link` ですべて宣言する。** 今の状態でできないものは、応答で外す（[3 章](#今の状態でできない遷移を外す)）。`{?listId}` は本文の値で埋まり、本文に無い名前は、たどる側が渡す。名前が違うときは `?authorId={id}` と書く。
- 本文にある名前を行き先が受けるのに、href に書いていなければ、起動時のログに警告が出る（`leaves out`）。わざとでなければ足す。
- 引数: 必須はそのまま、省略できるものは `@Nullable`（jspecify。数なら `@Nullable Integer`）、既定値は `@Default("1")`。型に合わない値と、必須の欠けは 400 になる。
- 複数の値は `List<Integer> ids`。`?ids=1&ids=2`、JSON の配列、同じ `name` のチェックボックスを受ける。何も選ばないフォームは名前ごと届かないので `@Default({})` を付ける。リンクは `{?ids*}`。
- **表のように行を並べる入力**は、record の `List` で受ける（`List<Guest> guests`）。フォームの欄は `guests[0][name]`、`guests[0][phone]` と書き、JSON は `{"guests": [{"name": …}]}` で送る。
  - 番号は、どの欄が同じ行かを示すだけで、続いていなくてよい。`guests[][name]` は、行が決まらないので 400 になる。
  - Spring MVC と Thymeleaf の `guests[0].name` も、同じ行として受ける。`guests[a][name]` や `guests.0.name` のように、並びの名前に似た書き間違いは 400 になる。
  - リンク、`@Embed`、`client`、HAL の `self` でも、同じ `{?guests*}` で運べる。フォームの値の代わりにストーリーで書くときは、並び全部を書く。
  - 行に置けるのは、1 つの値と `List` だけ。record やファイルを置くと、起動時に断られる。
  - 合わない欄は `guests.0.phone` の誤りになる。
- enum と日付は、そのままの型で本文と引数に使う。enum は `@JsonProperty("low")` のように外の名前を付ける。URI では大小を区別しない。

- 一覧の `page` は、リンクの `{?page}` に入れない。入れると、今のページで埋まる。たどる側が `?page=2` を渡す。

- **書き込みの入力も、`{?orderId,trackingNumber}` のように href に書く。** 本文に無い名前は HAL の href に残るので、たどる側は、何を渡せばよいかが分かる。

- 絞り込みの条件（期間、種類）は本文にも入れる。一覧から詳細、予約へのリンクが、それで埋まる。

**しない:** エンティティが見つからないときに例外を投げる。リンクを文字列で本文に入れる。

## 2. 断る

断るのは例外ではなく、応答です。`Resource<T>` の `T` は成功の型のまま、理由を `problem` に入れます。

```java
Resource.notFound(Map.of("message", "Todo not found", "todoId", todoId))   // 404
Resource.conflict(Map.of("message", "List name is already used"))           // 409
Resource.refused(403, Map.of("message", "…"))                               // そのほか
```

同じ断り方は、[`Problems`](examples/todo-bear/src/main/java/todo/resource/app/Problems.java) のように 1 か所に集めます。例外（`ResourceException`）は、引数の欠けやスキーマ違反のように、メソッドを呼ぶ前に分かる誤り（400、405）に、枠組みが投げます。

- 分かれ目は、だれが断ったか。リソースが中身を見て断るなら、400 でも `Resource.refused(400, …)`。
- 今の状態によって断る 409 には、`message` のほかに**今の状態も入れる**（`"status", request.status()`）。受け取った側が、次にできることを決められる。
- 画面では、リソースが断れば `problem.html`、枠組みが断れば `error.html` になる。入力の誤りは、項目ごとの `errors`（`field`、`type`、`message`）として、`error.html` と HAL の本文で見られる。文は `messages.properties` に `input.title=…` と書く。リソースごとに変えるなら `input.request-reject.comment=…`、どれにも当たらないときの文は `input=…`。

## 3. 書き込む

メソッドは、作る・直す・消すとの対応ではなく、**もう 1 度送ってよいか**で選びます。GET は状態を変えません。PUT と DELETE は、2 度送っても 1 度と同じ結果になります。2 度送ると 2 度起きるものは POST です。

| すること | メソッド | 成功の応答 |
|---|---|---|
| 作る | `onPost` | `Resource.created("/todo", Map.of("todoId", id), new TodoRef(…))`（201 と Location） |
| 直す・遷移する | `onPut` | `Resource.seeOther("/todo", Map.of("todoId", id))`（303 と Location） |
| 消す | `onDelete` | `Resource.seeOther("/todos", Map.of("listId", …))`（303 と Location） |

- 行き先の値は `Map` で渡す。符号化され、`&` や日本語が入っていても 1 つの値のまま届く。文字列につなぐと、`a&b=c` は引数が割れる。
- 書き込みは、行き先を `Location` で答える。たどる側は、そこを GET した状態を次の状態にする。
- `Location` にそのまま連結してよいのは、サーバーが作った id だけ。利用者の文字を入れるときは、`UriComponentsBuilder` などで符号化する（Spring の `redirect:` と同じ）。
- 303 は、結果を見に行かせる決まり。画面と API を同じリソースから出すときに合う。API だけで、呼ぶ側が見に行かないなら、`204` でもよい。
- 書く前に対象を読み、無ければ 404。
- **項目の書き換えでなく、決まりのある遷移（終わらせる、承認する、取り消す）は、専用のリソースにする**（`todo-complete`、`todo-reopen`）。だれができるか、どの状態からできるかが、項目の編集と違うため。
- rel の名前は、遷移なら動詞（`goTodo`、`doCompleteTodo`）、`@Embed` なら名詞（`author`、`comments`）。
- id は `IdGenerator`、時刻は `java.time.Clock` を注入する。テストが値を固定できる。

**項目が多い入力**は record で受けます。component が、それぞれ引数になります（例: [`TodoCreateInput`](examples/todo-bear/src/main/java/todo/resource/app/TodoCreateInput.java)）。

**送らない・空・値の 3 通り**を分けるときは、`@Nullable String` で受けます。null は「送らなかった」で元のまま、空文字は「外す」（例: [`TodoUpdateInput`](examples/todo-bear/src/main/java/todo/resource/app/TodoUpdateInput.java)）。

文字でない引数（数、日付、enum）の空の欄は、送らなかったのと同じに扱われます。検索の空欄にはそれでよいのですが、一部だけ直す操作では、消した値が黙って元のまま残ります。直す操作では、これらも文字で受け、空はスキーマに断らせます（例: [`NewAmount`](examples/approval/src/main/java/approval/resource/app/NewAmount.java)）。

### 今の状態によって断る遷移

SQL の `WHERE` が今の状態を確かめ、更新した行数で分かれます。先に読んで `if` で判断するだけだと、2 人が同時に押したときに両方通ります。

```java
@Transactional
Resource<Void> onPut(String todoId) {
    if (command.publish(todoId, clock.instant()) == 0) {
        // 読み直して、無ければ 404、すでにその状態なら 303、ほかの状態なら 409
    }
    …
}
```

### 今の状態でできない遷移を外す

`withhold` は、宣言したリンクのうち、今できないものを応答から外します。API の `_links` にも、画面にも出ません。元は「遷移 → 出発できる状態」の表 1 つにして、SQL の `WHERE` と揃えます（例: [`OrderTransitions`](examples/orders-api/src/main/java/orders/resource/app/OrderTransitions.java)）。

```java
Map.of("doPayOrder", Set.of(RESERVED), "doCancelOrder", Set.of(PLACED, RESERVED, PAID))   // SQL: status IN ('placed', 'reserved', 'paid')

return Resource.ok(body).withhold(notFrom(order.status()));
```

- **守りは `WHERE` と 409 のまま。** `withhold` は案内で、書き忘れても、押せば断られる。
- 読む人によって変わるリンク（自分のものか、承認者か）も、同じように外す。
- 断りを確かめるストーリーがたどるリンクは、外さない。外したリンクはたどれず、409 まで届かない。
- **相手がプログラムなら、次にすることを本文の `nextStep` に、rel の名前で書く。** リンクは「できること」、`nextStep` は「次にすること」。手順が増えても、相手は直さずに進める（例: [`OrderResource`](examples/orders-api/src/main/java/orders/resource/app/OrderResource.java)）。
- 外のプログラムには、URL でなく番号（`orderId`）を覚えさせ、毎回、入り口からたどらせる（例: [`Shopper`](examples/orders-client/src/main/java/shopper/Shopper.java)）。URL は変えられるが、番号と rel は約束になる。

ストーリーの終わりの状態に出ないことも決まりです。「終わったものだけ消す」なら、終わっていないものが残ることをテストで確かめます。

書き込みが 2 つ以上あるときは `@Transactional`（Spring のもの）を付けます。リソースのメソッドかクラスに、そのまま付けられます。

**4xx と 5xx を返すと、例外を投げたときと同じに、書いたものは戻ります。** 設定は要りません。

- 断っても残す記録（ログインに失敗した回数など）は、別の Bean の `@Transactional(propagation = REQUIRES_NEW)` で書く。
- `@Transactional` のリソースが、同じく `@Transactional` のリソースを `client` で呼んで断られたら、呼んだ側の書き込みも戻る。断りを `forward()` で返せば、そのまま 409 になる。続けて成功を返すと `UnexpectedRollbackException`（500）になる。例外を捕まえて続けたときの Spring と同じ。
- 断られても続けたいなら、呼ばれる側を `REQUIRES_NEW` か `NESTED` にする（JPA では、`NESTED` は既定で使えない）。
- 呼ばれた GET の 404 は、呼んだ側を戻さない。`@Transactional` の無いリソースの断りも、戻さない。

`WHERE` で守れるのは、更新する行そのものの状態です。「重なる行が無いこと」は、書き込みが 1 つずつ進む SQLite では守れますが、ほかのデータベースでは排他制約かロックが要るはずです（まだ試していません）。

### 日付だけで変わる状態

「延滞」のように、だれも何もしなくても変わる状態は保存しません。人がしたこと（貸した、返した）だけを保存し、`loan.state(today)` の 1 か所で決めます。SQL には `:today` を渡し、時計を読む Bean は 1 つにします（例: [`Loan`](examples/lending/src/main/java/lending/domain/Loan.java)）。

## 4. データベース（BDR）

インターフェイスと SQL ファイルを結びます。実装クラスは書きません。

```java
public interface TodoQuery {
    @DbQuery(value = "todo_item", factory = TodoFactory.class)
    Optional<Todo> item(String todoId);

    @DbQuery(value = "todo_list", factory = TodoFactory.class)
    @Pager(20)
    Pages<Todo> list(int listId, @Nullable Boolean done);
}

public interface TodoCommand {
    /** Changes nothing when the todo is already done. */
    @DbQuery("todo_complete")
    int complete(String todoId, Instant completedAt);
}
```

- `@DbQuery("todo_item")` は `todo_item.sql` を読む。SQL の `:todoId` は、引数の名前。
- 読む側（Query）と書く側（Command）のインターフェイスを分ける。
- 戻り値: `Optional<T>`、`List<T>`、`Pages<T>`、書き込みは `void` か `int`（変わった行数）。
- 列 `list_id` は、record の component `listId` に入る。列とエンティティの形が違うときだけ、`RowFactory<Row, Entity>` を書く（例: [`TodoFactory`](examples/todo-domain/src/main/java/todo/domain/TodoFactory.java)）。factory は Bean を受け取れる。
- `Pages.page(n)` は、範囲外の `n` を最初か最後のページに丸める。
- `Instant` は `yyyy-MM-dd HH:mm:ss`（UTC）で保存する。ほかの形で保存するときは、String で受け渡し、形を決める場所を 1 つにする。
- 1 列だけの SELECT は `List<String>` で、BLOB は `byte[]` で受け渡せる。
- `@Pager` の SQL は `ORDER BY` で終える。`LIMIT` は書かない。順が決まらないと、同じ行が 2 ページに出たり抜けたりする。
- 文が 2 つ以上ある書き込みは、前の文にも最後の文と同じ条件を書く。最後の文だけが 0 行だと例外になる。取り消すのは呼び出し側の `@Transactional`。
- `AVG` や割り算は `BigDecimal` か `double` で受ける。
- `LocalDateTime` は列の値そのまま、`Instant` は UTC の時点。迷ったら `Instant`。
- SQL に書く真偽は `TRUE` と `FALSE` にする。PostgreSQL は、真偽の列に 1 と 0 を受けない。
- PostgreSQL では、外せる時刻の条件に `CAST(:from AS timestamp) IS NULL` と書く。MySQL では、時点を `DATETIME` の列に入れる（`TIMESTAMP` は、サーバーの時間帯で黙ってずれる）。
- SQLite は接続の URL に `foreign_keys=on&busy_timeout=5000&transaction_mode=IMMEDIATE` を付ける。外部キーは既定で効かず、読んでから書くトランザクションは同時に走ると失敗する。
- SQL ファイルが無い、引数の名前が合わない、などは起動時に落ちる。
- 設定: `bear.media-query.sql-dir`（既定は `sql/`）、`bear.media-query.packages`（`@SpringBootApplication` の下にインターフェイスが無いとき）。

**Fake:** 同じインターフェイスを実装した `@Component @Profile("fake")` を置くと、そちらが使われます（例: [`FakeTodos`](examples/todo-domain/src/main/java/todo/domain/FakeTodos.java)）。SQL の条件と並びも、同じ結果にします。

- `item(String)` のように同じ形で戻り値の違うメソッドがぶつかるときは、データを 1 つの Bean に置き、Fake をインターフェイスごとに分ける（例: [`FakeDb`](examples/sales-import/src/main/java/sales/domain/FakeDb.java)）。
- `@Transactional` を使うなら、Fake のときも `DataSource` が要る。Fake のデータは、失敗しても戻らない。
- 見本データを入れる処理は、開発とテストだけで動かす。

### 2 版目から

前の版のデータベースが残っています。`schema/1.sql`、`2.sql` のように番号を付け、適用した番号を覚えます（例: [`Migrations`](examples/clinic/src/main/java/clinic/domain/Migrations.java)）。前の版のファイルを開くテストを置き、テストのデータベースは毎回作り直します。

## 5. JSON Schema

```java
@JsonSchema(value = "todoRef.json", params = "todo_create.json")
Resource<TodoRef> onPost(TodoCreateInput input)
```

- `params`（`json_validate/`）に合わない入力は 400。文字数や範囲の決まりは、Java でなくここに書く。名前は要求の名前（引数と、record の項目の名前）で、`@JsonProperty` で変えた名前ではない。
- 利用者に見せる文は、`errorMessage` でその項目の横に書ける。決まりごとに分けるなら `{"minItems": "1 人以上書いてください", "maxItems": "5 人までです"}`。破った決まりにいちばん近い文が、その項目の誤り（`errors` の `message`）になる。
  - 送られない `@Nullable` の項目は、Schema には `null` として届くので、`required` でなく `type` の誤りになる。決まりごとに分けるときは `"type"` の文を書く。`spring.jackson.default-property-inclusion=non_null` なら `null` も届かないので、`required` に挙げた項目だけが、`required` の誤りになる。
  - `@Nullable` でも `@Default` でもない項目が欠けたときは、Schema より前に枠組みが断る。その文は `messages.properties` に書く（`input.title.required=…`）。
- 文を選ぶ順番は、項目を名指しする `messages.properties` の文（`input.request-reject.comment=…`、`input.comment=…`）、`errorMessage`、`input.*.maxLength=…`、`input=…`。
- `value`（`json_schema/`）に合わない本文は 500。断る応答は検証しない。
- Bean Validation の `@Valid` と `@NotBlank` なども、引数と、入力の record に付けられる。合わなければ、同じ形の 400 になる（`type` は `NotBlank` のような注釈の名前）。`spring-boot-starter-validation` が要り、無ければ起動しない。record の中の制約は、引数に `@Valid` を付けたときだけ効く。

## 6. ほかのリソースを合わせる

```java
@Embed(rel = "author", src = "app://self/author?id={authorId}")
Resource<Article> onGet(int id)
```

- `src` は引数で埋まり、無ければ本文の値で埋まる。本文の型には混ざらず、HAL では `_embedded`、画面では `${author.name}` になる。
- `@Embed` は応答 1 つに付く。本文が一覧のとき、行ごとの値を使う `src` は、起動時に断られる。行ごとなら次の `crawl` を使う。
- `src` が名指す本文の値が null なら、読まない。rel も出ない。
- `rel = Embed.SELF` は、相手の状態、コード、リンクを、そのまま自分のものにする。ページが使う。メソッドは `Resource<Void>` を返す。
- 一覧の行ごとに関連を読むときは、`@Link(…, crawl = "tree")` を宣言し、`#link=crawl:tree` で取る。
- 行の数だけ SQL が出るときは、そのリンクに `loader = CommentLoader.class` を付ける。`DataLoader<Key, List<Comment>>` を実装した `@Component` で、`Key` はリンクの引数と同じ名前の record。同じ階層の行の分が 1 度に渡るので、`IN (:postIds)` で読み、`groupingBy(c -> new Key(c.postId()))` で返す。
- 相手が 404 なら、木では null か空のリスト、画面と HAL では rel が無い。画面は `th:if="${author}"` で見分ける。
- 関連の無い行は返さなくてよい。`List` なら空のリスト、それ以外は null になる。

**しない:** 権限を確かめるリソースへのリンクに loader を付ける。loader は相手のメソッドを呼ばないので、`@ApproverOnly` も `@JsonSchema` も効かない。

## 7. 画面（Page）

```java
@ResourceUri("page://self/todos")
class TodoListPage {
    @Embed(rel = Embed.SELF, src = "app://self/todos{?listId,done,page}")
    Resource<Void> onGet(int listId, @Nullable Boolean done, @Default("1") int page) {
        return Resource.empty();
    }

    Resource<Object> onPost(int listId, String title, …) {
        return client.request(Method.POST, "app://self/todos", Map.of("listId", listId, "title", title)).forward();
    }
}
```

- `page://self/todos` の画面は `templates/page/todos.html`（Thymeleaf）。テンプレートは、API の本文と同じ名前で値を見る。
- フォームは GET と POST だけ。PUT と DELETE の遷移には、POST を受けるページを作り、app に渡す。
- **`action` と `href` は `th:action="@{/todos}"` のように書く。** Spring Security の CSRF トークンは、`th:action` のフォームにだけ入る。素の `action` だと 403 になる。
- 利用者が入力する項目は、ページでは `@Nullable String` で受け、そのまま app に渡す。必須にすると、欠けたときにページの手前で 400 になり、app が見るほかの項目の誤りを一緒に出せない。
- フォームの改行（CR LF）は LF 1 文字にしてから渡すので、`maxLength` は `<textarea maxlength>` と同じに数える。NUL の入った文字と、UTF-8 でない入力は 400 になる。
- レイアウトの引数に、本文と同じ名前を付けない。`page(title, …)` とすると、画面の `${title}` が本文の題名でなくレイアウトの引数になる。
- `th:if` と `th:replace` を同じ要素に書かない。`th:replace` が先に効く。
- 出すかどうかが状態や読む人で変わるリンクとフォームは、`_links` で書く。`<form th:if="${_links.doSubmitRequest}" th:action="${_links.doSubmitRequest.href}" method="post">`。本文の値で埋まった href が入り、外したものは null。条件を足すときは `${_links.x} and ${条件}` と、式を分ける。一覧の行のリンクは、まだ手で書く。
- ログイン中の名前のように、どの画面にも要る本文に無いことは、小さな Bean で渡す（例: [`Viewer`](examples/approval/src/main/java/approval/view/Viewer.java)）。
- リンクとフォームの `class` に rel を書く。ストーリーは、これをたどる。
- 断られたときは、どのページでも `templates/problem.html`。リクエストが合わないときと、パスが無いときは `templates/error.html`。`client.request` の `ResourceException` は、ページで捕まえずに任せる。
- `th:utext` と `th:replace` の引数に `${@bean…}` は書けない。先に `th:with` で受ける。
- `bear.resource.http.page=/` で画面、`bear.resource.http.app=/api` で HAL の API を HTTP に出す。両方を同時に出せる。誤りは、画面の側では HTML、API の側では JSON になる。
- app のコードが、無い URI や無いメソッドを呼ぶのは、プログラムの誤りで 500 になる。

## 8. ログインと権限

Spring Security を使います。例は [`approval/security`](examples/approval/src/main/java/approval/security) です。

- 引数は、すべて要求から埋まる。`@AuthenticationPrincipal`、`Principal`、`@RequestHeader`、`@CookieValue`、`@RequestParam` などは、付けると起動時に断られる。
- 今のユーザーは、小さなインターフェイス（[`CurrentUser`](examples/approval/src/main/java/approval/domain/CurrentUser.java)）で受け取る。ログインしていなければ、これが `ResourceException(401, …)` を投げる。リソースは `SecurityContextHolder` を直接見ない。ストーリーのテストは、これを差し替える。
- 役割で決まる可否は、メソッドに宣言する（[`@ApproverOnly`](examples/approval/src/main/java/approval/security/ApproverOnly.java)）。中身は `@PreAuthorize` と `@HandleAuthorizationDenied` で、断りを例外でなく `Resource.refused(403, …)` の応答にする。
- 宣言を付け忘れたリソースがあれば、起動時に落とす（[`DeclaredAccess`](examples/approval/src/main/java/approval/security/DeclaredAccess.java)）。**権限を付けるときは、これを最初に入れる。** 入れてはいけない人の話は書き忘れるので、ストーリーが全部通っても、守れているとは言えない。登録された全リソースをログインなしで呼ぶテストも 1 本置く。
- `/favicon.ico` は、だれでも読めるようにする。ログインが要ると、ブラウザの要求が新しいセッションを始め、起動直後のログインが 403 になる。
- 持ち主で決まる可否は、データを読んで決める。他人のものは、無いときと同じ 404 にする。
- `@Embed` は、既定では同じスレッドで読むので、ログイン中のユーザーがそのまま見える。Executor を渡して並列にするときは、SecurityContext も渡す。
- ログインが無いアプリでも、画面のフォームには CSRF の守りが要る（[`SecurityConfiguration`](examples/sales-import/src/main/java/sales/web/SecurityConfiguration.java)）。API をブラウザのセッションで使わせるなら、API でも外さない。

## 9. ファイル

```java
Resource<Void> onPost(String requestId, @Nullable UploadedFile attachment)   // フォームの項目名が引数の名前
Resource<Download> onGet(String attachmentId)                                 // 保存させる。画面には出さない
```

`UploadedFile` の `mediaType` と名前は、送った側が書いたものです。受け入れる種類と大きさは、リソースが確かめます。

- Spring Boot の上限は、既定で 1 ファイル 1MB。`spring.servlet.multipart.max-file-size` と `max-request-size` を、決まりの上限より少し大きくする。そうすると、超えたことをリソースが自分の文で断れる。
- その設定も超えるファイルは、リソースに届かず 413 になる。それも自分の文で断るなら、`messages.properties` に `upload.tooLarge=…` と書く。code や本文も決めるなら、`OversizedUpload` の Bean を置く（例: [`TooLargeFile`](examples/sales-import/src/main/java/sales/resource/app/TooLargeFile.java)）。Tomcat だけで働く。`server.tomcat.max-swallow-size` も、上限より大きくする。
- ページから app へは、`client.request(Method.POST, uri, query, Map.of("attachment", attachment))` で渡す。

## 10. リソースでない仕事

決まった時刻の処理は `@Scheduled` の Bean に置き、Query と Command を使います（例: [`ImportRunner`](examples/sales-import/src/main/java/sales/batch/ImportRunner.java)）。

- 1 件ごとに確定する処理は、別の Bean の `@Transactional` メソッドにする。同じクラスの中から呼んでも、トランザクションにならない。
- メールは、確定したあとに送る。送れなくても、確定した仕事は戻さない。
- テストでは止めておき（`cron` に `-`）、`run()` を直接呼ぶ。

## 11. ストーリー

```java
new StoryRunner(client).run(story, "/kata/golden");
```

`app://self/todos?listId=1#link=self:goTodo?todoId=x,self:doCompleteTodo` は、一覧から 1 件を開き、終わった印を付けます。`#link=` の中は、利用者が押す順です。`?` の後ろは、利用者が選んだ値です。リンクは宣言したメソッドで送られ、201 と 303 は `Location` をたどります。

ふだんの `ResourceClient` は、URI の中の GET のリンクしかたどりません。書き込みのリンクもたどるのは、`client.followingWrites()` だけです。プログラムに rel を書いて `client.follow(response, "doCompleteTodo", Map.of())` とすれば、ふだんのクライアントでも、宣言したメソッドで送ります。`client.request(PUT, …)` のように直接呼んだときは、303 の先へは進みません。

**golden が無いアプリ**では、同じ URI を自分でたどります。

```java
var user = client.followingWrites();
var end = user.request(Method.GET, "app://self/todos?listId=1#link=self:goTodo?todoId=x,self:doCompleteTodo");
```

`StoryRunner` は golden と比べるので、PHP と `tools/stree` が要ります。

**`HttpStoryRunner`** は、同じ行を HTTP でたどります。フォームからは、ブラウザーと同じように、画面が値を入れた項目を拾います。利用者が書く値は行に書きます。ログインは、たどる前に `send("POST", "/login", …)` で済ませます。行に `screen` を書くと、終わりの画面に出た言葉も比べます。`次へ (/inbox?page=2)` のように行き先ごと書くと、行き先も比べます。

**記録に残さない値**は、名前で伏せます。`birthDate` と書けば、`partner_birth_date` や、行の中の `birthDate` も伏せます。golden では `[FILTERED]` になります。

```java
new StoryRunner(client, Set.of("birthDate", "phone")).run(story, "/kata/golden");
new HttpStoryRunner(base, headers, "/kata", Set.of("birthDate", "phone")).run(story);   // Story Docs に載る HTTP の記録
```

例: [`AbstractStoryTest`](examples/todo-bear/src/test/java/todo/AbstractStoryTest.java)（Fake と SQL の両方）、[`ApiStoryTest`](examples/todo-bear/src/test/java/todo/ApiStoryTest.java)、[`PageStoryTest`](examples/todo-bear/src/test/java/todo/PageStoryTest.java)。

### 設計と照らし合わせる

ALPS に書いたことを、リソースと比べます。アプリごとに、テストを 1 本置きます（例: [`AlpsTest`](examples/clinic/src/test/java/clinic/AlpsTest.java)）。

```java
@Test
void theApplicationIsWhatTheDesignSays() {
    new AlpsContract(registry).verify();   // ResourceRegistry は @Autowired
}
```

状態とリソース、遷移とリンク、遷移の項目と引数、状態の項目と JSON Schema を比べ、違いを `alps.json` の行と、クラスやスキーマの名前で言います。**仕様を変えるときは、ALPS を先に直してこれを流します。** 直す所の一覧になります。

- わざと違うものは、`.except("出た 1 行", "理由")` と 1 件ずつ書く。
- 見るのは名前だけ。受け取った引数で絞っているか、画面の `href`、権限は見ない。ストーリーと、別の値の行を置いたテストで確かめる。

詳しくは [`story/README.md`](story/README.md)。

## 12. キャッシュ

```java
@ResourceUri("app://self/notice")
@CacheableResource
class NoticeResource { … }
```

- `@CacheableResource` の `onGet` の引数は、文字、数、日付、enum と、そのリストか record。自分で作った値の型は、起動時に断られる。`String` で受けて、中で作る。
- `@CacheableResource` は、だれにでも同じ状態の GET にだけ付ける。ログイン中の人や Cookie を読むもの、フォームのあるページには付けない。フォームには、その人だけの CSRF トークンが入る。
- 書き込みは、変わったものを `@Purge` で宣言する。自分の URI と、`@Embed` した親は、宣言しなくても古くなる。
- 自分の SQL で、ほかのリソースの状態でもある行を読んだら、`@DependsOnResource` で宣言する。
- 消えるのは `@Transactional` のコミットのあと。
- golden はキャッシュなし（`NoOpCacheManager`）で比べる。

## 13. いまの Spring アプリに入れる

starter を足しただけでは、何も変わりません。リソースは HTTP に出ず、Controller が受けて返す形式も同じです。

**外側を残す形。** URL も JSON も変えず、中だけを移します。Controller は残し、`ResourceClient` を呼んで、いまの DTO に詰めます。関連を `@Embed` に分けたい GET から始めます。

```java
@GetMapping("/{id}")
ArticleResponse get(@PathVariable Long id) {
    return ArticleResponse.from(client.get("app://self/article?id=" + id));
}
```

**JPA で書く形。** Repository をリソースで受け、`@Transactional` を付け、断りを返します。Service に例外を投げさせて直す必要はありません。

```java
@Transactional
Resource<Void> onPut(Long id, @Valid ArticleUpdate input) {
    var article = articles.findById(id).orElse(null);
    if (article == null) {
        return Problems.notFound("Article", id);
    }

    if (article.getVersion() != input.version()) {
        return Problems.changedBySomeoneElse();
    }

    article.edit(input.title(), input.body());
    try {
        articles.flush();   // 同時に直した人がいれば、ここで分かる
    } catch (ObjectOptimisticLockingFailureException e) {
        return Problems.changedBySomeoneElse();
    }

    return Resource.seeOther("/article", Map.of("id", id));
}
```

- Service に残っている書き込みが例外を投げるなら、リソースで捕まえて断りに直す。`@Transactional` は付けたままでよく、断りを返せば全部戻る。成功を返すと `UnexpectedRollbackException`（500）になる。
- `th:field` と `BindingResult` を使う入力フォームは、移さない。`th:field` はページのリソースでは動かない。いまの Controller のまま、送る先だけ `client` にできる。
- `@WebMvcTest` にリソースは入らない。`ResourceClient.of(new OneArticle(), …)` の Bean を、代役のリソースで作る。代役には `@Profile("stand-in")` を付け、ほかのテストのスキャンに拾わせない。
- `spring.jackson.property-naming-strategy=SNAKE_CASE` は本文の名前だけを変える。引数は `authorId` のままで、`json_validate/` にもその名前で書く。

**しない:** `bear.resource.http.app` を設定する。中だけで使うつもりのリソースも、すべて URL になる。entity を本文にする。

## 確かめること

- [ ] `AlpsContract` が通り、`.except` のどれにも理由がある
- [ ] 決まりのひとつひとつに、守るコードかスキーマか SQL がある
- [ ] リソースに `if` で書いた状態の判断と、`withhold` の表は、SQL の `WHERE` と揃っている
- [ ] 断る応答は、すべて `message` を持つ
- [ ] `Instant.now()` と `UUID.randomUUID()` が、リソースに無い
- [ ] リンクの引数が増えたら、画面の `href` も直した。一覧の絞り込みの条件は、別の値の行を置いて、出ないことを確かめた
- [ ] Fake と実 DB の両方で、同じストーリーが通る
- [ ] 条件の付いた DELETE と UPDATE は、対象でない行が残ることも確かめた（ストーリーの終わりの状態には出ないことがある）
