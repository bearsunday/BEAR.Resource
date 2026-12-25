# bear-resource-core

アプリの中のものを URI で名指しし、`get`、`post`、`put` で扱い、リンクでつなぐためのライブラリです。JDK 21 と、注釈だけの [JSpecify](https://jspecify.dev/) があれば動きます。Spring も HTTP サーバーも JSON も要りません。

## 準備

まだ公開していません。このリポジトリの `java/` で `mvn install -pl core -am` を実行すると、手元で使えます。

```xml
<properties>
  <maven.compiler.release>21</maven.compiler.release>
  <maven.compiler.parameters>true</maven.compiler.parameters>
</properties>
<dependencies>
  <dependency>
    <groupId>io.github.bearsunday</groupId>
    <artifactId>bear-resource-core</artifactId>
    <version>0.1.0-SNAPSHOT</version>
  </dependency>
</dependencies>
```

**`maven.compiler.parameters` は必須です。** 引数を名前で埋めるので、名前を class ファイルに残します。Gradle なら `options.compilerArgs.add("-parameters")`。無ければ、起動時にそう言って止まります。

## 最小の例

`Main.java`:

```java
import bear.resource.Embed;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceClient;
import bear.resource.ResourceUri;
import java.util.Map;

public class Main {
    record Book(int id, String title, int authorId) {
    }

    record Author(int id, String name) {
    }

    @ResourceUri("app://self/book")
    static class BookResource {
        @Embed(rel = "author", src = "app://self/author?id={authorId}")
        @Link(rel = "author", href = "app://self/author?id={authorId}")
        Resource<Book> onGet(int id) {
            return id == 1 ? Resource.ok(new Book(1, "こころ", 7)) : Resource.notFound(Map.of("message", "本 " + id + " はありません"));
        }
    }

    @ResourceUri("app://self/author")
    static class AuthorResource {
        Resource<Author> onGet(int id) {
            return Resource.ok(new Author(id, "夏目漱石"));
        }
    }

    public static void main(String[] args) {
        var client = ResourceClient.of(new BookResource(), new AuthorResource());

        var book = client.get("app://self/book?id=1");
        System.out.println(book.code() + " " + book.content());
        System.out.println(book.embedded().get("author").content());
        System.out.println(client.get("app://self/book?id=1#link=self:author").content());

        var none = client.get("app://self/book?id=2");
        System.out.println(none.code() + " " + none.content());
    }
}
```

```
200 Book[id=1, title=こころ, authorId=7]
Author[id=7, name=夏目漱石]
Author[id=7, name=夏目漱石]
404 {message=本 2 はありません}
```

書き込み、`crawl`、テストまで含む例は [`examples/plain`](../examples/plain) にあります。

## 使い方

- **組み立て**: `ResourceClient.of(...)` に、`@ResourceUri` のオブジェクトと、リンクが名指しする `DataLoader` を渡す。行き先の無いリンクや、名前の合わない引数があれば、ここで `LinkException` になる。
- **引数**: URI の文字を、引数の型に変える。数、`true` と `false`、enum（大文字と小文字は問わない）、`java.time` の日付と時刻、`UUID`、`BigDecimal` など（[`JdkConverter`](src/main/java/bear/resource/JdkConverter.java)）。省ける引数には、`org.jspecify.annotations.Nullable` か `@Default("1")` を付ける。ほかの `@Nullable` は見ない。文字列でない引数に空の値（`?page=`）が来たら、送らなかったのと同じ。文字列の空は、空のまま届く。
- **複数の値**: 引数を `List<Integer> ids` と書くと、`?ids=1&ids=2`、`Map.of("ids", List.of(1, 2))` を受ける。リンクは `{?ids*}`。送らないことがあるなら、空のリストにする `@Default({})` か、null にする `@Nullable` を付ける。1 つの値の引数に複数届けば 400。
- **本文を型で受ける**: `client.get("app://self/book?id=1").body(Book.class)`。断られたときと、型が違うときは例外。断られることがあるなら、先に `code()` を見る。
- **`@Embed` の相手が無いとき**: 本文の値が null で必須の引数が埋まらなければ、読まない。`embedded()` にその rel は無い。
- **書き込み**: `client.request(Method.POST, "app://self/books", Map.of("title", "三四郎"))`。
- **リンク**: `#link=self:author` はリンク先に進み、`new:author` は本文に足し、`crawl:名前` は一覧の各行に足す。`new` と `crawl` の本文は、record ではなく `Map` になる。たどるのは GET のリンクだけ。
- **断り**: リソースが断れば、`Response` の `code()` と `content()` に出る。引数が合わなければ `ResourceException` で、`code()` は 400、`errors()` に項目ごとの理由がある。無い URI や、受け付けないメソッドを呼んだときの `code()` は 500。呼ぶのはプログラムなので、利用者の誤り（404）にはしない。

## 自分で組み立てる

自分の型を引数にするときや、リソースが `ResourceClient` を使うときは、`of` の中身を自分で書く。オブジェクトは最初のリクエストで取り出すので、循環しない。

```java
var registry = new ResourceRegistry();
var jdk = new JdkConverter();
var client = new ResourceClient(registry, ResourceClient.Options.of(
        (value, type, parameter) -> type == Isbn.class ? Isbn.parse(value) : jdk.convert(value, type, parameter)));

var shelf = new ShelfPage(client);
registry.register(ShelfPage.class, () -> shelf);
registry.verifyLinks();
```

`List<Isbn>` のときも、変換は値 1 つごとに呼ばれる。record は 1 つの値ではなく入力のまとまりとして扱い、部品ごとに埋める。`Isbn` のような 1 つの値の型は、class にする。

## core に無いもの

`@JsonSchema` は宣言だけで、core は検証しない。検証、HTTP、HAL、画面は [`spring-boot-starter`](../spring-boot-starter) にある。

jar のモジュール名は `bear.resource`（`Automatic-Module-Name`）。モジュールに分けたアプリでは、リソースのパッケージを `opens` する。
