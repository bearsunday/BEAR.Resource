# ストーリーと Story Docs

このモジュールは 3 つのことをします。

1. ストーリー（使う人がたどるリンクと、終わりの状態）を、リソース、HAL、HTML のどれかでたどり、期待と比べる。
2. 設計（ALPS）と、リソースを照らし合わせる。
3. テストが残したものから **Story Docs** を作る。決まりごとに、それを確かめるストーリー、画面、たどった道を並べた、人が読む文書です。

Story Docs は自分では何も実行しません。決まりと説明の文は人が書いたもの、道と値と画面はテストが実際に見たものです。

## ストーリーを書いて、たどる

`stories.json` の 1 行が 1 つのストーリーです。

```json
{"name": "User cannot create two lists with the same name", "flow": ["flow-user-split-lists"],
 "uri": "app://self/lists#link=self:doCreateList?listName=Work", "code": 409, "path": "/lists",
 "body": {"message": "List name is already used"}, "description": "Creating a list with the existing name \"Work\" is refused with 409.", "apiOnly": false}
```

```java
new StoryRunner(client).run(story, "/kata/golden");                                  // リソース。通った道も golden と比べる
new HttpStoryRunner(URI.create("http://localhost:" + port), Map.of("Accept", "text/html")).run(story);  // 画面。Accept が html でなければ API
```

どちらの `run` も、結果を `target/story` に残します。設定は要りません。

| 場所 | 中身 |
|---|---|
| `results/` | 通ったか。失敗なら、その文 |
| `html/`、`http/` | やり取りの記録。[BEAR.DevTools](https://github.com/bearsunday/BEAR.DevTools) の `HttpResource` と同じ形で、`story-docs` と `story-screens` も読める |
| `contract.json` | 設計との違いと、わざとならその理由 |
| `received/` | golden と違った、または golden がまだ無い木 |

**毎回同じ結果になるように、時刻と ID をテストで固定してください。** 固定しないと、Story Docs の差分に毎回それが出ます。ポート、日付、Cookie、CSRF のトークンは、記録するときに落とします。`Map.of` は起動のたびに並びが変わるので、断りの本文は項目の名前の順に並べ直して記録します。成功の本文には record を使ってください。

## 設計と照らし合わせる

```java
@Autowired
private ResourceRegistry registry;

@Test
void theApplicationIsWhatTheDesignSays() {
    new AlpsContract(registry).verify();
}
```

`alps.json` と、`app://` のリソースの名前を比べます。

| 設計 | コード |
|---|---|
| 状態と、そこから出る遷移 | リソースの `onGet` と、その `@Link` の rel |
| `safe`、`unsafe`、`idempotent` | GET、POST、PUT か DELETE。PATCH は `unsafe` でも `idempotent` でもよい |
| 遷移の下の項目 | 行き先のメソッドの引数（record と、`List<record>` の行は開く）と、`@Link` の href |
| 状態の下の項目 | `@JsonSchema` のスキーマ。無ければ本文の型 |

どのリソースがどの状態かは、書かなくて構いません。`goTodo` の行き先が ALPS では `#Todo` なので、rel が `goTodo` の `@Link` の先がその状態です。どのリンクも行かない状態だけ、`.state("NoticeFeed", "app://self/notice-feed")` と教えます。

違いは、設計の行と、コードの場所で出ます。

```
doBook takes doctorId, and POST app://self/bookings does not
    design: alps.json:80
    code:   clinic.resource.app.BookingsResource.onPost
```

わざと違うものは、その 1 行を理由と一緒に書きます。まとめて外す書き方はありません。違いが無くなると、消すまで落ちます。

```java
new AlpsContract(registry)
        .except("NoticeList has empty, and noticeList.json does not", "A sentence of the screen; the API answers an empty list")
        .verify();
```

- `?token={applicationToken}` のように名前を変えて渡すと、`token` は設計の `applicationToken` と見なします。
- 一覧の行ごとの遷移は、行のグループの中に書けます（`{"id": "slots", "descriptor": [{"href": "#time"}, {"href": "#doBook"}]}`）。そのグループを持つ状態の遷移と見なします。
- 設計が `#lines` とだけ書いた一覧の中身は、比べません。
- href は、本文にある値を渡しているかと、GET が必須とする引数を書いているかを見ます。PUT の項目と、`@Default` のある引数は見ません。
- **見るのは名前だけです。** 受け取った `doctorId` を SQL が使っているか、値が正しいか、だれが見られるかは、ストーリーで確かめます。同じ名前が本文と一覧の行の両方にあると、片方が消えても分かりません。

## 決まりとつなぐ

`src/test/resources/stories.md` の決まりの下に、それを確かめるものを書きます。

```markdown
- As a user, I want to split my todos into lists, so that work and personal todos do not get mixed.
  - Flow: flow-user-split-lists
  - Rule: Two lists cannot have the same name.
    - Story: User cannot create two lists with the same name
  - Rule: A list name is at most 50 characters.
```

- `Story` は `stories.json` の `name`、`Test` は JUnit のテスト（`todo.ApiStoryTest#aTitleThatIsTooLongIsRefused`）、`Note` は自由な文です。
- 日本語でも書けます。`フロー`、`決まり`、`ストーリー`、`テスト`、`補足`。文書の見出しも日本語になります。
- 決まりの文が 2 か所で同じとき、一覧では、だれの何の決まりかを横に添えます。
- ログインするアプリケーションでは、`stories.json` の `actor` の番号がだれかを、`- Actor 1: Hanako, an applicant`（`- 操作する人 1: 山田花子（申請者）`）と書きます。
- 決まりの一部しか確かめていないときは、`Note` にそう書きます。
- 無いストーリーや無いテストを書くと、文書を作らずに止まります。`Test` は、あるかどうかだけを調べ、通ったかは見ません。

何も書かれていない決まり（上の 2 つ目）は「確かめるものが無い」、どの決まりにも書かれていないストーリーは「決まりに結ばれていない」として、どちらも一覧の先頭に出ます。

## 作る

モジュールの `pom.xml` に 1 行足します。

```xml
<properties><story.docs.skip>false</story.docs.skip></properties>
```

```bash
npm install playwright && npx playwright install chromium   # 画面の画像を撮るなら
mvn -Pstory-docs -Dmaven.test.failure.ignore=true -pl examples/todo-bear -am clean test
open examples/todo-bear/docs/stories/index.html
```

`-Dmaven.test.failure.ignore=true` を付けると、失敗したストーリーがあっても文書ができ、そこに「失敗」と出ます。CI の合否には、付けずに動かしてください。

`docs/stories` に、同じ内容が 2 つの形でできます。

| | 使い道 | 中身 |
|---|---|---|
| `*.md` | **Git に入れ、差分で読む** | 決まり、たどった道、確かめた値、画面の言葉。画面の無いストーリーは API のやり取り |
| `*.html` と `screens/` | ブラウザーで読む。Git には入れない | 上のものに、画面の画像、HTTP の記録、通った道の木を足したもの |

ブラウザーでは `index.html` → 決まりの一覧 → ストーリー、の順に読みます。index の最後の Unfollowed Transitions（たどられていない遷移）は、ALPS にあるのに、どのストーリーもたどっていない遷移です。400 以上で終わったストーリーと失敗したストーリーは、たどったことに数えません。その隣の Not as the Design Says（設計と違う所）は、`AlpsContract` が見つけた違いです。`.except` に書いた理由も出ます。照らし合わせるテストが無ければ、この節も出ません。

Node.js か Playwright が無ければ、画像の代わりに画面の言葉が出ます。`.md` は、画像を撮っても撮らなくても同じです。

### リンクの行き先と、どの画面にもある言葉

画面の言葉では、リンクのうしろに行き先を書きます。`1 / 2 次へ (/inbox?sort=amount&page=2)` のようになるので、「次へ」が並べ方の引数を忘れると、その行の差分に出ます。

- 一覧の行（`li`、`tr`）の中のリンクには書きません。どの行も、ID だけが違う同じ行き先になるためです。`nav` の中なら、`li` でも書きます。**行のリンクの行き先の間違いは、差分に出ません。** そのリンクをたどるストーリーで確かめます。
- UUID と時刻は `…`、名前に `token`、`csrf`、`secret`、`passw` を含む値は `***` にします。自分のサーバーの名前とポート、`#` だけのリンク、`tel:` や `mailto:` は書きません。
- フォームの送り先と、隠した項目は書きません。

`body` のすぐ下の `header`、`nav`、`footer` は、ログインしている人ごとに、半分より多くの画面で同じ言葉なら、index の「どの画面にもある言葉」に 1 度だけ書きます。ストーリーのページでは省き、違う言葉の画面にはその言葉を、まるごと無い画面には無いことを書きます。上の帯を変えたときの差分は、ログインしている人ごとに 1 か所と、それと違う画面の分だけになります。だれの画面に何が増えたかも、そこで見比べられます。

### 載せない値

`docs/stories` は Git に入るので、個人の情報に当たる値は、テストのときに名前で伏せます。

```java
new StoryRunner(client, Set.of("birthDate", "phone"))                          // 木（received/ も）
new HttpStoryRunner(base, headers, "/kata", Set.of("birthDate", "phone"))      // HTTP の記録
```

- 名前の一部が合えば伏せます。大文字と小文字、`_`、`-` は区別しません。
- 木では `[FILTERED]` になり、その要求は `replayable: false` になります。HTTP の記録では、送った値、URL、JSON、画面の入力欄が `***` になります。`type="password"` の欄の値と、その欄に送った値は、名前を渡さなくても `***` になります。
- `token`、`csrf`、`password`、`secret`、`cookie`、`apiKey` のような名前は、書かなくても伏せます。JSON の応答、URL、応答ヘッダー、画面の入力欄と `<meta>`、失敗したストーリーの理由の文のどれでも同じです。
- **画面に文として出た値、画像、`stories.json` に書いた値は、伏せません。** 画面の中の JavaScript に書いた値も同じです。見本データに、本物の値を使わないでください。

### 横にある情報を見るストーリー

`#link=new:goAuthor` は、リンクの先を見て、元の所に戻ります。HAL では、見た状態が rel の名前で終わりの body に足されるので、`"goAuthor.name": "Ann"` と確かめられます。画面は変わりません。次のリンクは、元の画面からたどります。
`new:doLogin` のように書き込みを断られても、利用者は元の所にいるので、ストーリーは続きます。断りの本文が rel の名前で足されます。書き込みの 404、405、500 番台と、読むだけのリンクが断られたとき（403 など）は、そこで終わりです。

### 場所を変える

パスを変えるときは、`bear.resource.story.StoryDocs` に渡します（括弧は既定）。

- `--stories=`（`src/test/resources/kata/stories.json`。無ければ `--rules` の隣の `stories.json`）、`--golden=`（`src/test/resources/kata/golden`）
- `--rules=`（`src/test/resources/stories.md`）、`--alps=`（`src/test/resources/alps.json`）
- `--public=`（`src/main/resources/static`。画面の CSS と画像）
- `--out=`（`docs/stories`）、`--node=`（`node`。空なら画像を撮らない）

## リソースを使わないアプリに足す

`@Controller` と Thymeleaf で書いたアプリでも、リソースを 1 つも書かずに、画面をたどるストーリーと Story Docs を足せます。本体のクラスパスには何も増えません。Spring Boot 4 と Java 21 で確かめています。Spring Boot 3.5 では、`jackson-annotations` を 2.21 に上げれば動きました（小さなアプリで確かめただけです）。

**1. 依存を 1 行足す。** ほかに付いてくるのは、テストの範囲の core、jsoup、commonmark だけです。

```xml
<dependency><groupId>io.github.bearsunday</groupId><artifactId>bear-resource-story</artifactId><version>0.1.0-SNAPSHOT</version><scope>test</scope></dependency>
```

**2. たどるリンクとフォームに、名前を class で付ける。** 開くものは `go…`、変えるものは `do…` とします。

```html
<a class="goArticle" th:href="@{/articles/{id}(id=${article.id})}" th:text="${article.title}"></a>
<form class="doCreateArticle" th:action="@{/articles}" method="post">
```

**3. 決まりを `src/test/resources/stories.md` に、ストーリーを `stories.json` に書く。** 画面では `body` を比べません。代わりに `screen` に、終わりの画面にある言葉を書きます。

```json
[{"name": "Employee writes an article", "actor": 1, "code": 200, "path": "/articles/4",
  "uri": "app://self/articles#link=self:goNewArticle,self:doCreateArticle?title=Holidays&body=Ask+early.&authorId=2",
  "screen": ["Holidays\nby Abe\nAsk early."]}]
```

- `app://self` は、そのアプリ自身です。後ろは最初に開く URL、`#link=` は押す順です。
- `screen` の 1 つは、画面の言葉の 1 行そのまま、または続いた数行です。1 度動かすと、失敗の文と Story Docs に画面の言葉が出るので、それを読んで写します。`次へ (/inbox?page=2)` のように行き先ごと写すと、行き先も比べます。伏せた値は `***` のまま写します。行の間に何も無いことも確かめるので、「下書きは一覧に出ない」は、一覧の行を続けて書けば確かめられます。
- **`screen` を必ず書いてください。** 書かなければ、番号とパスしか比べません。Spring の画面は、断るときも 200 を返すことが多いので、番号では断りと成功を区別できません。
- 一覧の行は、値で選びます。`self:goArticle?articleId=2` は、パスか `href` の query か隠しフィールドに `2` を持つ `goArticle` を押します。値を持つ行が無ければ失敗します。
- パスの値は、`/articles/2` のように、名前（`articleId`、`article`）の語のうしろにあるものと見ます。違う値なら失敗します。`id`、`uuid`、`slug` は、パスのどこかと見ます。`/users/1/orders` に `page=2` や `page=1` を書けば、query（POST なら本文）に足して送ります。
- **パスのどこにあるか名前から分からない値は、違っていても気付けないことがあります。** リンクが 1 つだけで、`/archive/2026` に `year=2025`、`/posts/hello` に `title=world` と書くと、値を足してそのまま送ります。`screen` に、開いた画面だけにある言葉を書いてください。

**4. テストを 1 つ書く。**

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(FixedTime.class)                  // 止めた Clock の @Primary の Bean
@Sql({"/reset.sql", "/data.sql"})         // 1 件ごとに、見本のデータに戻す
class StoryTest {
    @LocalServerPort
    private int port;

    static List<Story> stories() {
        return Story.load("/stories.json");
    }

    @ParameterizedTest
    @MethodSource("stories")
    void story(Story story) {
        var browser = new HttpStoryRunner(URI.create("http://localhost:" + port), Map.of("Accept", "text/html", "Accept-Language", "en"));
        if (story.actor() != null) {      // Spring Security が作るログイン画面のフォームの class は login-form
            browser.follow("app://self/login#link=self:login-form?username=user&password=password");
        }

        browser.run(story);
    }
}
```

- サーバーは別のスレッドで動くので、テストに `@Transactional` を付けても、見本のデータは見えず、元にも戻りません。`@Sql` で消して入れ直します。自動で振る番号も戻します（H2 なら `TRUNCATE TABLE article RESTART IDENTITY`）。
- 本体が `UUID.randomUUID()` や `LocalDate.now()` を直接呼んでいれば、そこだけは本体を直します。`Clock` と、Spring の `org.springframework.util.IdGenerator` を Bean にして受け取り、テストで `() -> new UUID(0, 1)` に替えます。
- 自分で作ったログイン画面なら、そのフォームに `class="doLogin"` を付けて、同じようにたどります。CSRF のトークンは、ブラウザーと同じように、フォームのものを送ります。

**5. 作る。** `docs/stories/*.md` を Git に入れ、`*.html` と `screens/` は入れません。

```bash
mvn test exec:java -Dexec.mainClass=bear.resource.story.StoryDocs -Dexec.classpathScope=test
```

`src/test/resources/alps.json` は無くても作れます。遷移の一覧を書いて置くと、「たどられていない遷移」と、画面の状態の名前が出ます。

**たどれないもの。** JavaScript が書き換える画面と、JavaScript が送るフォームはたどれません。リンクを返さない JSON の API は、1 回の GET だけを確かめられます（`Accept` を `application/json` にし、`body` と比べる）。API や、画面にボタンが無いことで守っている決まりには、今ある MockMvc のテストを `Test:` でつなぎます。

## 変わった所を読む

専用の道具はありません。`docs/stories/*.md` も golden も文字のファイルなので、Git と pull request の差分で読みます。

- 同じ動きなら、作り直しても 1 文字も変わりません。
- 決まりの文を変えると、`rules.md` のその決まりと、それを確かめるストーリーのページのその行が変わります。決まりには番号を付けていないので、間に 1 つ足しても、ほかの行は動きません。
- 画面の中身が変わると、その画面を通るストーリーの「画面の言葉」に出ます。golden には URI と番号しか無いので、**並び順や文言の変化は、golden ではなくここで見つかります。**
- 見た目だけの変化（CSS）は差分に出ません。画像で見てください。

golden の木が変わったときは、読んで納得してから写します。

```bash
git diff --no-index src/test/resources/kata/golden/<ストーリー>.stree.txt target/story/received/<ストーリー>.stree.txt
cp target/story/received/<ストーリー>.stree.txt src/test/resources/kata/golden/
```

## PHP 版（BEAR.DevTools）との違い

- 決まりの一覧と、決まりとストーリーのつながり、失敗と未実行の表示は、PHP 版には無い。
- PHP 版の Markdown は記録と画像も含む。こちらの Markdown は差分で読む分だけを持ち、記録と画像は HTML に出す。
- ストーリーのページは、画面を先、記録を後に置く。押したボタンの文字、入れた値、画面での値の見え方も書く。
- 画像はページ全体を 2 倍の細かさで撮る（PHP 版は 1280×900）。
- 画面の言葉では、リンクの行き先を書き、どの画面にもある言葉を index にまとめる。
- 画面の言葉では、選べるボタンを `[ ]`、選んであるものを `[*]`、選べないものを `[-]` と書く。
- 画面の値の見え方は、値の名前と同じ class の要素から取る。
- ALPS の遷移の図（作るには Node.js の `asd` が別に要る）、`--alps-url`、`--source-url`、`story-accept` は無い。
- 記録を PHP 版の `story-docs` に読ませると、index の道すじと、たどられていない遷移は同じになる（ToDo と稟議で確かめた）。golden の木を描く `stree` には、今も PHP が要る。文書を作るだけなら要らない。
