# BEAR.Resource-Java

Spring Boot の上で動くライブラリです。情報に URI の名前を付け、次に行ける所をリンクで宣言します。テストはそのリンクをたどり、見たことを、人が読む文書（Story Docs）にします。公開前の版です。

- **できあがる物を見る:** [社内の稟議の Story Docs](examples/approval/docs/stories/index.md)
- **なぜ作ったか、測った結果:** [`whitepaper.md`](whitepaper.md)
- **始める:** [`tutorial.md`](tutorial.md)。今ある Spring の画面に Story Docs だけを足すなら[こちら](story/README.md#リソースを使わないアプリに足す)
- **書き方:** [`kata.md`](kata.md)。作りながら分かったことは [`journal.md`](journal.md)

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

## `@RestController` と何が違うか

`@RestController` は、HTTP の要求とメソッドを結びます。BEAR.Resource は、アプリの情報に URI を付け、そのつながりを宣言します。HTTP に出すのは、その使い道の 1 つです。

| | `@RestController` | BEAR.Resource |
|---|---|---|
| 呼べるところ | HTTP | HTTP、画面、ほかのリソース、テスト。どこからも同じ URI |
| 次に何ができるか | 呼ぶ側が URL を組み立てる（Spring HATEOAS を足せば返せる） | `@Link` に書く。行き先と引数の名前を起動時に検査し、応答にも出す |
| 何からできているか | メソッドの中で集める | `@Embed` に書く。部品が変われば、合わせた応答のキャッシュも古くなる |
| 受け取る値と返す形 | 引数の型と Bean Validation。返す形は型から文書にする | 引数の型と JSON Schema。返す形も実行時に検査する |
| テスト | URL を呼び、結果を比べる | リンクの名前をたどる。同じ 1 本を API でも画面でも使う |

行数と正しさでは、差は付きませんでした（[比較](#ふつうの-spring-で書いたものとの比較)）。

**向かないもの:**

- 次の操作も関連も無い、単純な呼び出しの API。`@RestController` で足ります。同じアプリに両方を置けます。
- 流し続ける応答と WebFlux。
- `/articles/1` のように、パスの途中に値を置く URL。`/article?id=1` の形になります。

## 人が読む文書にする

`mvn -Pstory-docs -pl examples/approval -am test` で、決まりごとにストーリーと画面を並べた文書（Story Docs）が `examples/approval/docs/stories` にできます。決まりの文は人が書いたもの、道と値と画面はテストが実際に見たものです。Markdown は Git に入れ、差分で読みます。詳しくは [story/README.md](story/README.md)。

## 約束する型

公開前の版なので、型は変わることがあります。変えないつもりのものは、名前で言うと `Resource`、`Link`、`Embed`、`Method`、`ResourceUri`、`JsonSchema`、`Default` と、パッケージ `bear.resource` です。`public` でないものは、断りなく変えます。

## 動かす

JDK 21、Maven、PHP 8.2 以上と Composer が要ります。PHP は golden の木を描く `stree` にだけ使います。

```bash
composer install -d tools/stree
mvn verify
java -jar examples/todo-bear/target/todo-bear-0.1.0-SNAPSHOT.jar --spring.datasource.url=jdbc:sqlite:todo.sqlite3 --todo.sample-data=true
```

`mvn` の代わりに `./mvnw` が使えます。Maven を入れる必要はありません。開発への参加と版の出し方は [`CONTRIBUTING.md`](CONTRIBUTING.md) にあります。

`http://localhost:8080/lists` で画面が開きます。`--todo.sample-data=true` は、空のデータベースに見本データを入れます。`--bear.resource.http.app=/api` を付けると、画面と並べて、`/api` の下に HAL の API が出ます。例の API への書き込みには、画面と同じセッションの Cookie と、画面の `_csrf` の値を入れた `X-CSRF-TOKEN` ヘッダーが要ります（無ければ 403）。

日本語のファイル名を持つアプリをビルドするときは、`LC_ALL=C.UTF-8` のような UTF-8 のロケールが要ります。無いと、Maven がそのファイルを黙って写しません。

## 構成

| ディレクトリ | 中身 |
|---|---|
| `core` | リソース、リンク、`@Embed`、クライアント。Spring に依存せず、単体でも使える（[`core/README.md`](core/README.md)） |
| `spring-boot-starter` | `@ResourceUri` のクラスを Bean にし、起動時にリンクを検査する。HAL、Thymeleaf の画面、JSON Schema、ファイルの受け渡し |
| `media-query` | インターフェイスと SQL ファイルを結ぶ（[Ray.MediaQuery](https://github.com/ray-di/Ray.MediaQuery) の考え方） |
| `story` | ストーリーを、リソース、HAL、HTML のどれかでたどり、終わりの状態を確かめる。リソースでは、通った道も golden と比べる |
| `cache` | `@CacheableResource`、`@DependsOnResource`、`@Purge`、`@Embed` の依存、ETag と 304（[`cache/README.md`](cache/README.md)） |
| `openapi` | 宣言から OpenAPI 3.1 を作り、`/openapi.json` で答える（[`openapi/README.md`](openapi/README.md)） |
| `examples/plain` | `core` だけで書いた小さなプログラム。Spring を使わない |
| `examples/todo-domain` | エンティティ、Query と Command、SQL、Fake |
| `examples/todo-bear` | 全ストーリーを、app と page のリソースで書いたもの |
| `examples/approval` | 社内の稟議。ログイン、承認者だけの操作、資料の添付 |
| `examples/sales-import` | 店の売上の CSV の取り込み。ファイルの検査、決まった時刻の処理 |
| `examples/event` | イベントの告知と参加申込。満席と同時の申込、控えの秘密のリンク。BEAR.Kata には設計だけがあり、PHP 版は無い |
| `examples/clinic` | 診療所の予約。作ったあとで仕様を 3 回変えた。PHP 版は無い |
| `examples/lending` | 備品の貸し出し。日付だけで状態が変わる（受け取り待ち、延滞）。仕様から作ったもので、PHP 版は無い |
| `examples/orders-api` | 画面の無い注文の API。今の状態でできる操作だけをリンクに出す。PHP 版は無い |
| `examples/orders-client` | その API の入り口の URL だけを知っている、別のプログラム。BEAR.Resource を使わない |
| `examples/street-notices` | 商店街のお知らせ。PHP 版のソースを見て移植したもの |
| `examples/todo-spring` | ストーリー 1 本を Controller と Service で書いたもの（比較用） |

## 例のアプリの正解

題材は [BEAR.Kata](https://github.com/bearsunday/BEAR.Kata/tree/1.x/examples/apps) の 4 つのアプリと、[MyVendor.StreetNotices](https://github.com/bearsunday/MyVendor.StreetNotices)（`106ca99`）です。PHP 版のあるものは、そのストーリーの行（ToDo 17 件、稟議 60 件、売上の取り込み 20 件、商店街のお知らせ 31 件）を、PHP 版で採った結果（golden）と JSON Schema で判定します。

## 型だけで伝わるか

`approval` と `sales-import` は、PHP のソースも golden もストーリーの行も見ていないエージェントが、[`kata.md`](kata.md) と ToDo の例だけを手本に書いた。渡したのは、`stories.md`、ALPS、設計の決定（`kata.md`）、JSON Schema、SQL、テーブル定義、見本データである。書き終わってから、手を入れる前に golden と比べた。

| | リソース（Fake と SQLite） | 画面 | HAL |
|---|---|---|---|
| 稟議 | 60 件中 59 件 | 33 件中 33 件 | 未確認 |
| 売上の取り込み | 20 件中 18 件 | 17 件中 17 件 | 17 件中 17 件 |

外れた 3 件は次の 2 つで、どちらも渡した資料に書いていなかった。今は直してあり、すべて一致する。

- 409 の本文に、今の状態が無かった（2 件）。`kata.md` の書き漏らしで、書き足した。
- 承認者は、判断待ちの稟議を申請者と同じ画面でも開ける（1 件）。

書いている間に迷ったことも聞き取り、`kata.md` に足した。足したあとの版を別のエージェントに渡し、稟議をもう一度書かせた。リソースは 60 件中 48 件、画面は 33 件中 33 件が一致した。外れた 12 件のうち 11 件は断りの文の句読点で、残る 1 件は前と同じ「承認者は…開ける」である。どちらも、資料に決まりが無い。**文の一字一句まで合わせたいなら、ストーリーに文をそのまま書く必要がある。**

## ふつうの Spring で書いたものとの比較

同じ資料から、`java/` を見ていないエージェントが、Controller と Service で売上の取り込みを書いた。

| | ふつうの Spring | `examples/sales-import` |
|---|---|---|
| 画面でたどるストーリー | 17 件中 17 件 | 17 件中 17 件 |
| Java の行数（空行、コメント、import、Fake を除く） | 890 | 888 |
| SQL を使わない Fake | 無い | ある |
| リンクと実装のずれ | API は、ALPS から作る仕組みを自作して起動時に検査。画面はテスト | 枠組みが起動時に検査 |

正しさと行数では差が付かなかった。どちらにもストーリーと ALPS を渡したので、効いたのは枠組みより資料のほうだと考えている。違いは、つながりの検査や Fake を、アプリごとに考えて作るか、はじめから決まっているかにある。1 本ずつの比較なので、一般化はできない。

## 決めたこと

- **正解を変えない。** `kata/` の SQL、Fake データ、JSON Schema、golden は BEAR.Kata `ff66382` の写しで、`stories.json` は `Stories.php` から `tools/export-stories.php` で書き出した。一致しなければ Java を直す。
- **合成は PHP 版の結果と比べる。** `@Embed`、`new`、`crawl` の期待値（`conformance.json`）は、BEAR.Resource 自身のテスト用リソースを `tools/export-conformance.php` で実行して書き出した。
- **失敗は `body` と別に持つ。** 404 の本文は `T` ではないので、`Resource<T>` の `problem` に置く。
- **合わせた状態も `body` と別に持つ。** `@Embed` の結果は `body` の型に混ぜず、横に置く。描くときに `_embedded` や `${author.name}` になる。
- **アプリのクライアントは GET のリンクだけをたどる。** URI だけで書き込みは起きない。リンクの `method` と 201・303 の `Location` に従うのは、ストーリーを実行するクライアントだけである。
- **`@Embed` は、既定では呼び出したスレッドで順に読む。** トランザクションやログイン中のユーザーのように、スレッドに結び付いた状態を保つため。
- **つながりは起動時に検査する。** リンクと `@Embed` の行き先、引数の名前、SQL ファイルとその `:name` が合わなければ起動しない。

## PHP 版との違い

- `crawl` の `DataLoader` は、引数の record をキーにした `Map` を返す。PHP は行を返し、列の名前で分ける。木の同じ深さは、親のリソースが分かれていても 1 回で読み、読んだ行の先のリンクもたどる。
- SQL ファイルに文が複数あっても、トランザクションにはならない。要るときは `@Transactional` を付ける。
- 引数の整数は Spring の変換に従うので、`0x10` は 16、全角の `１２` は 12 になる。
- JSON Schema の `\S` は、全角の空白を文字とみなす。
- 例のアプリは、`approval.sample-data=true` のように頼まれたときだけ、空のデータベースに見本データを入れる。頼まなければ表だけができる。プロファイル `dev-login`（だれでもだれかとしてログインできる）は、これも `true` にする。どちらも本番では使わない。
- `StoryRunner` は、改行を含む値の続きの行の字下げを除いて golden と比べる。golden を描いた `stree` と `tools/stree` の版で、描き方が違うため。
- `crawl` と `new` の相手が 404 か 410 なら、null か空のリストになる。403 などほかの断りは、全体の答えになる。断られた `@Embed` は、HAL と画面に出ない。PHP 版は、断りの本文がそのまま入る。
- `@Pager` は `LIMIT` と `OFFSET` を持つデータベースだけで動く。
