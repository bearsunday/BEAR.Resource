# bear-resource-cache（試作）

リソースの状態を URI で保存し、書き込みで古くする。[BEAR.QueryRepository](https://bearsunday.github.io/manuals/1.0/ja/cache.html) の考え方を、Spring の `CacheManager` の上に置いたものです。

```java
@ResourceUri("app://self/notice")
@CacheableResource
class NoticeResource {
    @Embed(rel = "author", src = "app://self/author?id={authorId}")
    Resource<Notice> onGet(String noticeId) { … }   // noticeId ごとに保存される

    @Purge(uri = "app://self/notices")              // 一覧の全ページ
    @Purge(uri = "app://self/shop?shopId={shopIds}")  // List なら 1 つずつ
    @Transactional
    Resource<Notice> onPut(String noticeId, String title, List<Integer> shopIds) { … }
}
```

- **自分の URI は宣言なしで消える。** `onPut` の引数のうち `onGet` にもある名前（ここでは `noticeId`）の状態が対象。同じ名前が 1 つも無ければ、そのリソースの全部が消える。
- **親は宣言しなくてよい。** `@Embed` した相手と、`onGet` の中で `ResourceClient` から読んだ相手（どちらも `@CacheableResource` のもの）が変われば、親も古くなる。
- **`crawl` の `DataLoader` が読んだものも、リンク先の URI の状態として入る。**
- **`onGet` が `ResourceClient` や `DataLoader` で `@CacheableResource` でない相手を読んだら、その状態は保存しない。** 相手が変わっても分からず、古い値が残るため。理由を、リソースごとに 1 度だけ警告のログに出す。保存するには、相手に `@CacheableResource` を付ける。付けられないなら、読む側に `@DependsOnResource`、相手を書くすべてのメソッドに、その相手の `@Purge` を付ける。`@Purge` の足りない宣言は、起動時に断る。
- **頼まずに中身だけを見せる相手は `@DependsOnResource` で宣言する。** 自分の SQL で読んだ行が、ほかのリソースの状態でもあるときに要る（下の「多対多」）。
- **`@Purge` で書かなかった引数は「どの値でも」。** `app://self/shop{?shopId}` は、その店の全ページ。行き先と引数の名前は起動時に検査する。
- 消えるのは、読んだ側だけ。`shop` が `shop-notice-ids` を埋め込んでいるとき、`shop` を消しても `shop-notice-ids` は残る。`@Purge` には、変わったもののほうを書く。
- リソースのメソッドでない書き込みからは、`ResourceCache` の `purge("app://self/notice?noticeId=1")` を呼ぶ。
- `bear.resource.http.app=/api` で出した API では、`If-None-Match` に 304 が返る。

### 並列に読む

`ResourceClient.Options` の bean に Executor を渡すと、保存が空のときも `@Embed` を同時に読みます。その中の `@Embed` も同じです。渡す Executor の条件は、キャッシュが無いときと同じです（スレッドの数に上限を付けない。ログイン中のユーザーが要るなら `DelegatingSecurityContextExecutor` で包む）。

```java
@Bean
ResourceClient.Options resourceClientOptions(ParameterConverter converter, BodyTree trees) {
    return ResourceClient.Options.of(converter).withTrees(trees).withEmbeds(Thread::startVirtualThread);
}
```

**固定数のプールは渡さないでください。** `@Embed` の中の `@Embed` が空きを待ち、外側がそれを待つので、全体が止まることがあります。Spring Boot の `applicationTaskExecutor` を渡すなら、`spring.threads.virtual.enabled=true` にします。

### 多対多

[`street-notices`](../examples/street-notices) のお店のページは、お知らせの題名を自分の SQL で並べます。お知らせを直したときに、出ていたお店のページだけを古くするには、お店ごとのお知らせの id を別のリソースにして、そこで依存を宣言します。

```java
@ResourceUri("app://self/shop-notice-ids")
@CacheableResource
class ShopNoticeIdsResource {
    @DependsOnResource(uri = "app://self/notice?noticeId={noticeIds}")   // 本文の List の 1 つずつ
    Resource<ShopNoticeIdsBody> onGet(int shopId) { … }                  // record ShopNoticeIdsBody(List<String> noticeIds)
}
```

`shop` はこれを `@Embed` します。書き込みは `@Purge(uri = "app://self/notice?noticeId={noticeId}")`（外れたお店が古くなる）と `@Purge(uri = "app://self/shop-notice-ids?shopId={shopIds}")`（新しく出るお店が古くなる）を宣言します。書く前のお店を読む必要はありません。

依存の数だけ、読むたびに保存先を引きます。1 つの状態に何百も付けるなら、メモリーの保存先か、`app://self/shop` を全部消す宣言のほうが向いています。

## 宣言する前に

**`@CacheableResource` は「見てよい人には、だれにでも同じ」という宣言です。** ログイン中のユーザー、セッション、Cookie、リクエストヘッダーを読むリソースには付けません。間違った宣言を、この module は見つけられません。

- 宣言しなければ保存しない。400 以上、`Set-Cookie` か `Vary` のある応答、メソッドが自分で `Cache-Control` に `private` か `no-store` を付けた応答も保存しない。
- HTTP の既定は `Cache-Control: private, no-cache`。書き込みで消せるのはアプリの中だけなので、ブラウザーには毎回尋ねさせる。緩めるときは、メソッドがヘッダーを付ける。
- `@CacheableResource` でないものを `@Embed` した応答には、ETag も Last-Modified も付かない。
- **権限で守ったリソースを、`onGet` の中で `ResourceClient` から読むリソースには付けない。** 最初の人が受け取った中身（または断り）が、全員の分として残る。`@Embed` なら、相手の認可が毎回働き、断られた部分のある応答には ETag が付かない。
- `@PreAuthorize` などは毎回働く。自作のアスペクトの認可は、`@Order` を `ResourceCache.ORDER` より小さくしないと、保存した状態が返るときに飛ばされる。

Spring の `@Cacheable` をリソースに付けると、起動時に断ります。クラスに付けても何も起きず、メソッドに付けると書き込みで消えない保存になるためです。

## 画面

画面には、CSRF トークンやログイン中の名前のように、本文に無い個人の値が入ります。そのため、`Embed.SELF` で見せた状態の `ETag`、`Last-Modified`、`Cache-Control` は、画面の応答に写しません（相手が `no-store` なら、画面も `no-store`。相手が `private` で、ページが自分では `private` と言わないときも同じ）。app の状態は保存され、画面は毎回描きます。Spring Security の `no-store` もそのまま残ります。

画面そのものが、だれにでも同じなら、ページに `@CacheableResource` を付けます。ETag と 304 が付きます（例: [`NoticeFeedPage`](../examples/street-notices/src/main/java/street/resource/page/NoticeFeedPage.java)）。フォームのあるページには付けません。304 で、前のセッションのトークンを持つ画面が出ます。

## 保存先

キャッシュの名前は `bear-resource`。`CacheManager` が無ければメモリーに置き、タグの版と合わせて 1 万件になるたびに空にします。大きさと時間は限らず、`@EnableCaching` だけを付けたときの Spring の `ConcurrentMapCacheManager` は件数も限らないので、本番では `spring-boot-starter-cache`（`@EnableCaching`）と Caffeine や Redis などを使い、件数と有効期間を決めてください。複数台なら、共有の保存先が要ります。1 台ずつのキャッシュでは、ほかの台の書き込みで消えません。

- **Caffeine**: `spring-boot-starter-cache` と `com.github.ben-manes.caffeine:caffeine` を足し、`@EnableCaching` を付け、`spring.cache.caffeine.spec=maximumSize=10000,expireAfterWrite=1h` のように決める。同じテストが通る。
- **Redis など、直列化する保存先**: 本文の record と、その中の record すべてに `implements Serializable` が要る。無いと、その GET が例外になる。Java の直列化で値を持つ保存先（`ConcurrentMapCacheManager.setStoreByValue(true)`）で同じテストが通ることまで確かめた。Redis そのものと、JSON の直列化では試していない。1 回読むのに依存の数だけ往復し、型や画面を変えて配るときは、前の版の中身と ETag が残るので、キーの接頭辞を変えるか消す。
- **止める**: `NoOpCacheManager`（`@EnableCaching` があれば `spring.cache.type=none`）なら、宣言が無いのと同じに動く。

既定の保存先は本文を参照のまま持つので、返した本文を書き換えてはいけません。

## 古い状態が残らないしくみ

Spring の `Cache` はタグで探せないので、タグごとに版（乱数）を置きます。状態は、**読む前に**取った版と一緒に保存し、すべての版が今と同じときだけ使います。消すとは、版を捨てることです。保存しなかった読み（404 など）のために作った版は、読み終わりに捨てます。読んでいる間に書き込みがあると、あとから保存されても版が違うので使われません。`@Embed` や `@DependsOnResource` の相手は読み始めてから分かるので、読んでいる間にアプリのどこかで消す処理があれば、その状態は保存しません。

書き込みがトランザクションの中なら、コミットのあとに消します。ロールバックなら消しません。トランザクションの中の GET は、保存した状態を使わず、保存もしません。

防げないもの:

- コミットから消すまでのわずかな間は、前の状態が返る。その間にアプリが落ちるか保存先につながらなければ、有効期間が来るまで残る。
- 遅れて追いつくデータベースの複製から読むと、消したあとに古い行を読んで保存する。
- トランザクションなしで一部だけ書いて例外になった書き込み、SQL の直接の書き込みは、消すきっかけが無い。
- 書いてコミットしてから 4xx で断るメソッド（`@Transactional` が無いか、`REQUIRES_NEW` で書いたもの）は、何も消さない。断った書き込みは、保存した状態を残す決まり（PHP 版と同じ）なので。書いたことを残して断るなら、`ResourceCache` の `purge` を呼ぶ。
- `onGet` が自分で始めたスレッドで読んだ相手は、依存に入らない。`ResourceClient` を bean の `ResourceClient.Options` を使わずに作ったときは、その client が Executor のスレッドや `DataLoader` で読んだ相手も、`@CacheableResource` でない相手も分からず、保存される。
- `Last-Modified` は秒までなので、`If-Modified-Since` だけを送るクライアントは、同じ秒の中の変更を見落とす。`If-None-Match` なら起きない。

## PHP 版との違い

| | BEAR.QueryRepository | ここ |
|---|---|---|
| タグ | 保存先のタグの機能 | 版の比較。どの `CacheManager` でも動く |
| `@Purge` | その URI だけ | 書かなかった引数は、どの値でもよい |
| URI のキー | 要求の引数 | `onGet` が受け取った値。既定値を省いても、`01` と書いても同じ |
| 保存の宣言 | `#[Cacheable]` | `@CacheableResource`。Spring の `@Cacheable` と取り違えないため |
| 依存の宣言 | `#[DependsOn]` | 埋め込みと、`ResourceClient` で読んだ相手は宣言なし。残りは `@DependsOnResource`（Spring に `@DependsOn` がある） |
| 親の本文 | 埋め込んだ状態も含めて保存 | 自分の状態だけを保存。埋め込みは相手の保存から組み立てる |
| ETag | QueryRepository が作る | 保存のたびの乱数。同じ内容に戻っても、前の ETag は有効にならない |
| 304 | リソースを動かす前に答える | 認可とリソースの呼び出しのあとに、Spring MVC が答える |
| `#[Refresh]`、`#[CacheableResponse]`、donut、CDN のタグ | ある | 無い |
