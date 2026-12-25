# bear-resource-openapi

`app` のリソースの宣言から OpenAPI 3.1 を作り、`/openapi.json` で答えます。書き足すものはありません。

```xml
<dependency>
  <groupId>io.github.bearsunday</groupId>
  <artifactId>bear-resource-openapi</artifactId>
</dependency>
```

`bear.resource.http.app` を書いたときだけ働きます。`/api` のように置いた場所は `servers` に入り、`paths` はリソースのパスのままです。題と版は、`spring.application.name` と `spring.application.version` です。起動時に作るので、`@JsonSchema` のファイルが無ければ、そこで止まります。

**`/openapi.json` は `/api` の外に出ます。** Spring Security で `/api/**` だけを守ると、全部のリソース、引数、スキーマが、だれにでも見えます。`/openapi.json` も守るか、出さないなら `bear.resource.openapi.enabled=false` にします。

## 何から作るか

| 宣言 | OpenAPI |
|---|---|
| `@ResourceUri`、`onGet` など | パス、メソッド、`operationId`（`onPut` の `/todo-complete` は `putTodoComplete`） |
| 引数の型、`@Nullable`、`@Default` | 型、必須、既定値 |
| `@JsonSchema(params)` | 引数の制約と説明。実行時の検証に使うものと同じファイル |
| `@JsonSchema(value)` | 応答の本文。`components/schemas` に、ファイルの名前で入る |
| `@Link` | HAL の `_links`、OpenAPI の `links`、相手の説明（どの rel で、どこから来るか） |
| `@Embed` | HAL の `_embedded` |

- **`@Nullable` でも必須になる引数がある。** 送らなかった値は、スキーマには null として渡る。スキーマが null を許さなければ 400 になるので、必須と書く。
- **書き込みの引数は、リンクの href にある名前をクエリに、残りを本文に置く。** サーバーはどちらでも受けるが、`_links` をたどるクライアントの送り方に合わせた。スキーマに `anyOf` のような、項目をまたぐ決まりがあれば、分けずに全部を本文に置く。
- `links` が埋めるのは、応答の本文の一番上にある値だけ。一覧の行の `todoId` のような、ほかの名前は、説明に「The client gives todoId.」と書く。

## 分からないことの書き方

**どの状態コードを返すかは、宣言に無い。** そのため、推測したコードは出さない。

| 応答 | 意味 |
|---|---|
| `2XX` | 成功。本文とリンクは、ここにある |
| `3XX` | GET 以外だけ。`Location` を GET する |
| `400` | 入力が合わない。項目ごとの `errors` が付く |
| `5XX` | サーバーの誤り |
| `default` | リソースが断った。404 か 409 かは書けない。本文はオブジェクトとだけ言う |

### ストーリーが見たコードを入れる

ストーリーを HTTP でたどると、返ったコードの記録が `target/story` に残る（[`story`](../story)）。その場所を渡すと、範囲の代わりに、見た番号を書く。

```bash
mvn test
java -jar target/app.jar --bear.resource.openapi.stories=target/story   # /openapi.json を受け取って配る
```

- 成功を 1 度でも見たメソッドは、`2XX` と `3XX` が `200`、`201`、`303` などになる。どのストーリーも見ていない成功のコードは、書かれない。
- 断りの `404` や `409` は、`default` の横に加わる。どのストーリーで起きたかも `description` に入る。
- 一度も通っていないメソッドは、上の表のまま。5xx は数えない。
- 読むのは起動時の 1 度だけ。記録が無ければ、何も変わらない。

`@JsonSchema` の無い本文は、項目を書かない。`Resource<Todo>` という型は分かるが、JSON の項目は約束されていないためである。

書かないもの: `summary`、`tags`、`securitySchemes`、Spring Security が返す 401 と 403、`page` のリソース、アプリが自分で足した `@RestController`。`/openapi.json` も、アプリのほかのパスと同じように Spring Security に守られる。

## 文書と動きが合うことを確かめる

テストに `FitsOpenApi` を入れると、アプリの応答を、すべて `/openapi.json` のスキーマで検査します（例: [`OpenApiTest`](../examples/todo-bear/src/test/java/todo/OpenApiTest.java)）。

```xml
<dependency>
  <groupId>io.github.bearsunday</groupId>
  <artifactId>bear-resource-openapi</artifactId>
  <type>test-jar</type>
  <scope>test</scope>
</dependency>
```

文書そのものは、OpenAPI 3.1 の公式のスキーマ（`src/test/resources/openapi-3.1.schema.json`、2022-10-07、Apache License 2.0）で検査します。
