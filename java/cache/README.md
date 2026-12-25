# bear-resource-cache（試作）

リソースの状態を URI で保存し、書き込みで古くする。[BEAR.QueryRepository](https://bearsunday.github.io/manuals/1.0/ja/cache.html) の考え方を、Spring の `CacheManager` の上に置いたものです。

```java
@ResourceUri("app://self/notice")
@Cacheable                                          // bear.resource.cache.Cacheable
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
- **親は宣言しなくてよい。** `@Embed` した相手と、`onGet` の中で `ResourceClient` から読んだ相手（どちらも `@Cacheable` のもの）が変われば、親も古くなる。
- **`@Purge` で書かなかった引数は「どの値でも」。** `app://self/shop{?shopId}` は、その店の全ページ。行き先と引数の名前は起動時に検査する。
- リソースのメソッドでない書き込みからは、`ResourceCache` の `purge("app://self/notice?noticeId=1")` を呼ぶ。
- `bear.resource.http.app=/api` で出した API では、`If-None-Match` に 304 が返る。

## 宣言する前に

**`@Cacheable` は「見てよい人には、だれにでも同じ」という宣言です。** ログイン中のユーザー、セッション、Cookie、リクエストヘッダーを読むリソースには付けません。間違った宣言を、この module は見つけられません。

- 宣言しなければ保存しない。400 以上、`Set-Cookie` か `Vary` のある応答、メソッドが自分で `Cache-Control` に `private` か `no-store` を付けた応答も保存しない。
- HTTP の既定は `Cache-Control: private, no-cache`。書き込みで消せるのはアプリの中だけなので、ブラウザーには毎回尋ねさせる。緩めるときは、メソッドがヘッダーを付ける。
- `@Cacheable` でないものを `@Embed` した応答には、ETag も Last-Modified も付かない。
- `@PreAuthorize` などは毎回働く。自作のアスペクトの認可は、`@Order` を `ResourceCache.ORDER` より小さくしないと、保存した状態が返るときに飛ばされる。

## 保存先

キャッシュの名前は `bear-resource`。`CacheManager` が無ければ `ConcurrentMapCacheManager` を使います。これは件数も時間も限らないので、本番では `spring-boot-starter-cache`（`@EnableCaching`）と Caffeine や Redis などを使い、件数と有効期間を決めてください。複数台なら、共有の保存先が要ります。1 台ずつのキャッシュでは、ほかの台の書き込みで消えません。

直列化する保存先では、本文の型が `Serializable` であるなど、その保存先の求める形が要ります。既定の保存先は本文を参照のまま持つので、返した本文を書き換えてはいけません。

## 古い状態が残らないしくみ

Spring の `Cache` はタグで探せないので、タグごとに版（乱数）を置きます。状態は、**読む前に**取った版と一緒に保存し、すべての版が今と同じときだけ使います。消すとは、版を捨てることです。読んでいる間に書き込みがあると、あとから保存されても版が違うので使われません。

書き込みがトランザクションの中なら、コミットのあとに消します。ロールバックなら消しません。トランザクションの中の GET は、保存した状態を使わず、保存もしません。

防げないもの:

- コミットから消すまでのわずかな間は、前の状態が返る。その間にアプリが落ちるか保存先につながらなければ、有効期間が来るまで残る。
- 遅れて追いつくデータベースの複製から読むと、消したあとに古い行を読んで保存する。
- トランザクションなしで一部だけ書いて例外になった書き込み、SQL の直接の書き込みは、消すきっかけが無い。
- `onGet` が別のスレッドで読んだ相手は、依存に入らない。
- `Last-Modified` は秒までなので、`If-Modified-Since` だけを送るクライアントは、同じ秒の中の変更を見落とす。`If-None-Match` なら起きない。

## PHP 版との違い

| | BEAR.QueryRepository | ここ |
|---|---|---|
| タグ | 保存先のタグの機能 | 版の比較。どの `CacheManager` でも動く |
| `@Purge` | その URI だけ | 書かなかった引数は、どの値でもよい |
| URI のキー | 要求の引数 | `onGet` が受け取った値。既定値を省いても、`01` と書いても同じ |
| 親の本文 | 埋め込んだ状態も含めて保存 | 自分の状態だけを保存。埋め込みは相手の保存から組み立てる |
| ETag | QueryRepository が作る | 保存のたびの乱数。同じ内容に戻っても、前の ETag は有効にならない |
| 304 | リソースを動かす前に答える | 認可とリソースの呼び出しのあとに、Spring MVC が答える |
| `#[Refresh]`、`#[CacheableResponse]`、donut、CDN のタグ | ある | 無い |
