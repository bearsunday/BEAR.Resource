# BEAR.Resource

## Hypermedia framework for object as a service

[![Scrutinizer Code Quality](https://scrutinizer-ci.com/g/bearsunday/BEAR.Resource/badges/quality-score.png?b=1.x)](https://scrutinizer-ci.com/g/bearsunday/BEAR.Resource/?branch=1.x)
[![codecov](https://codecov.io/gh/bearsunday/BEAR.Resource/branch/1.x/graph/badge.svg?token=eh3c9AF4Mr)](https://codecov.io/gh/bearsunday/BEAR.Resource)
[![Type Coverage](https://shepherd.dev/github/bearsunday/BEAR.Resource/coverage.svg)](https://shepherd.dev/github/bearsunday/BEAR.Resource)
[![Continuous Integration](https://github.com/bearsunday/BEAR.Resource/actions/workflows/continuous-integration.yml/badge.svg)](https://github.com/bearsunday/BEAR.Resource/actions/workflows/continuous-integration.yml)

**BEAR.Resource** はオブジェクトがリソースの振る舞いを持つHypermediaフレームワークです。
クライアントーサーバー、統一インターフェイス、ステートレス、相互接続したリソース表現、レイヤードコンポーネント等の
RESTのWebサービスの特徴をオブジェクトに持たせます。

既存のドメインモデルやアプリケーションの持つ情報を柔軟で長期運用を可能にするために、 アプリケーションをRESTセントリックなものにしAPI駆動開発を可能にします。

### リソースオブジェクト

リソースとして振る舞うオブジェクトがリソースオブジェクトです。

 * １つのURIのリソースが1クラスにマップされ、リソースクライアントを使ってリクエストします。
 * 統一されたリソースリクエストに対応したメソッドを持ち名前付き引き数でリクエストします。
 * メソッドはリクエストに応じてリソース状態を変更して自身`$this`を返します。

```php
<?php
namespace MyVendor\Sandbox\Blog;

class Author extends ResourceObject
{
    public $code = 200;

    public $headers = [
        'Content-Type' => 'application/json'
    ];

    public $body = [
        'id' =>1,
        'name' => 'koriym'
    ];

    #[Link(rel: 'blog', href: 'app://self/blog/post?author_id={id}')]
    public function onGet(int $id): static
    {
        return $this;
    }

    public function onPost(string $name) : ResourceObject
    {
        $this->code = 201; // created
        // ...
        return $this;
    }

    public function onPut(int $id, string $name) : ResourceObject
    {
        $this->code = 203; // no content
        //...
        return $this;
    }

    public function onDelete($id) : ResourceObject
    {
        $this->code = 203; // no content
        //...
        return $this;
    }
}
```

### インスタンスの取得

ディペンデンシーインジェクターを使ってクライアントインスタンスを取得します。

```php
use BEAR\Resource\ResourceInterface;

$resource = (new Injector(new ResourceModule('FakeVendor/Sandbox')))->getInstance(ResourceInterface::class);
```

### リソースリクエスト

URIとクエリーを使ってリソースをリクエストします。

```php
$user = $resource->get('app://self/user', ['id' => 1]);
```

 * このリクエストは[PSR0](https://github.com/php-fig/fig-standards/blob/master/accepted/PSR-0.md)に準拠した **MyVendor\Sandbox\Resource\App\User** クラスの **onGet($id)** メソッドに1を渡します。
 * 得られたリソースは **code**, **headers** それに **body**の３つのプロパティを持ちます。

```php
var_dump($user->body);
```

```php
Array
(
 [name] => Athos
 [age] => 15
 [blog_id] => 0
)
```

リソースリクエストには２種類の方法があります。即時実行(eager request)と遅延実行(lazy request)です。

### 即時実行

即時実行は通常のPHPのメソッドと同様にすぐに実行して結果を求めます。いくつかの書き方があります。

```php
$user = $resource
  ->get
  ->uri('app://self/user')
  ->withQuery(['id' => 1])
  ->eager
  ->request();
```

```php
$user = $resource->get->uri('app://self/user')(['id' => 1]);
```

```php
$user = $resource->uri('app://self/user')(['id' => 1]); // 'get' request method can be omitted
```

### 遅延実行
 
[遅延評価](https://ja.wikipedia.org/wiki/%E9%81%85%E5%BB%B6%E8%A9%95%E4%BE%A1)として Request to resource until the point at which it is needed. One common use case is that assign to template `the resource request object` not the instance.

```php
// get `ResourceRequest` objcet 
$user = $resource->get->uri('app://self/user')->withQuery(['id' => 1]);
// assign to the template
echo "User resource body is {$user}"; // same in the template enigne template
```

It is callable object, you can invoke with other parameters;

```php
// invoke
$user1 = $user(); // $id = 1
$user2 = $user(['id' => 2);
```

## ハイパーメディア

リソースは関連するリソースの [ハイパーリンク](http://en.wikipedia.org/wiki/Hyperlink)を持つ事ができます
メソッドに **#[Link]** 属性を付けてハイパーリンクを表します。

```php
use BEAR\Resource\Annotation\Link;

#[Link(rel: 'blog', href: 'app://self/blog?author_id={id}')]
```

**rel** でリレーション名を **href** (hyper reference)でリンク先URIを指定します。
URIは [URIテンプレート](http://code.google.com/p/uri-templates/)([rfc6570](http://tools.ietf.org/html/rfc6570))を用いて現在のリソースの値をアサインすることができます。

リンクには **self**, **new**, **crawl** といくつか種類があり効果的にリソースグラフを作成することができます。

### selfリンク

`linkSelf`はリンクを辿り、リンク先のリソースオブジェクトを返します。

```php
$blog = $resource
    ->get
    ->uri('app://self/user')
    ->withQuery(['id' => 0])
    ->linkSelf('blog')
    ->eager
    ->request();
```
**app://self/user** リソースをリクエストした結果で **blog** リンクを辿り、**app://self/blog** のリソースオブジェクトを返します。クラス、`uri`、`code`、ヘッダー、ボディ、`view` はすべて blog リソースのものです。
Webページでリンクをクリックしたように次のリソースに入れ替わります。

`->linkSelf('blog')->linkSelf('author')` や `#link=self:blog,self:author` のように続けると、最初の rel はリクエストしたメソッドの `#[Link]` から、後の rel は直前の self リンクが返したリソースの `onGet()` の `#[Link]` から探します。続く `linkNew` や `linkCrawl` もそのリソースに追加します。self リンクが返したリソースのコードが 400 以上のときは連鎖をそこで止め、そのリソースを返します。

### newリンク

`linkNew` はリンク先のリソースも追加取得します。

```php
$user = $resource
    ->get
    ->uri('app://self/user')
    ->withQuery(['id' => 0])
    ->linkNew('blog')
    ->eager
    ->request();
    
$blog = $user['blog'];
```

Webページで「新しいウインドウでリンクを表示」を行うように現在のリソースは保持したまま次のリソースを取得します。

### クロール

クロールはリスト（配列）になっているリソースを順番にリンクを辿り、複雑なリソースグラフを構成することができます。
クローラーがwebページをクロールするように、リソースクライアントはハイパーリンクをクロールしソースグラフを生成します。

author, post, meta, tag, tag/name がそれぞれ関連づけられてあるリソースグラフを考えてみます。
それぞれのリソースはハイパーリンクを持ちます。
このリソースグラフに **post-tree** という名前を付け、それぞれのリソースの `#[Link]` にクロール名とハイパーリファレンス **href** を指定します。

authorリソースにはpostリソースへのハイパーリンクがあります。1:nの関係です。
```php
#[Link(crawl: 'post-tree', rel: 'post', href: 'app://self/post?author_id={id}')]
public function onGet($id = null)
```

postリソースにはmetaリソースとtagリソースのハイパーリンクがあります。1:nの関係です。
```php
#[Link(crawl: 'post-tree', rel: 'meta', href: 'app://self/meta?post_id={id}')]
#[Link(crawl: 'post-tree', rel: 'tag', href: 'app://self/tag?post_id={id}')]
public function onGet($author_id)
{
```

tagリソースはIDだけでそのIDに対応するtag/nameリソースへのハイパーリンクがあります。1:1の関係です。

```php
#[Link(crawl: 'post-tree', rel: 'tag_name', href: 'app://self/tag/name?tag_id={tag_id}')]
public function onGet($post_id)
```

クロール名を指定してリクエストします。

```php
$graph = $resource
  ->get
  ->uri('app://self/marshal/author')
  ->linkCrawl('post-tree')
  ->eager
  ->request();
```

リソースクライアントはクロール名を持つ `#[Link]` を辿り、その **rel** 名でリソースを接続してリソースグラフを作成します。

```
var_export($graph->body);

array (
    0 =>
    array (
        'name' => 'Athos',
        'post' =>
        array (
            0 =>
            array (
                'author_id' => '1',
                'body' => 'Anna post #1',
                'meta' =>
                array (
                    0 =>
                    array (
                        'data' => 'meta 1',
                    ),
                ),
                'tag' =>
                array (
                    0 =>
                    array (
                        'tag_name' =>
                        array (
                            0 =>
                            array (
                                'name' => 'zim',
                            ),
                        ),
                    ),
 ...
```

### URIのリンク

リクエストの URI と `#[Embed]` の src は、`#link=` フラグメントで辿るリンクを指定できます。例えば `#link=self:blog` は、リソースの `#[Link(rel: 'blog')]` を辿ります。

リンクは `type:rel`（type は `self`・`new`・`crawl`）で表し、`type:rel?query` の形でクエリーを足せます。複数のリンクはカンマでつないで順に辿ります。

```php
$request = $resource
    ->get
    ->uri('app://self/user')
    ->withQuery(['id' => 0])
    ->linkSelf('blog')
    ->linkCrawl('post-tree');
echo $request->toUri(); // app://self/user?id=0#link=self:blog,crawl:post-tree

$ro = $resource->get('app://self/user?id=0#link=self:blog,crawl:post-tree'); // 同じリクエスト
```

リンク先の URI は、`#[Link]` の href を body の値で埋めて作ります。

```php
class Order extends ResourceObject
{
    #[Link(rel: 'payment', href: 'app://self/payment{?id}')]
    #[Link(rel: 'item', href: 'app://self/item{?id}')]
    public function onGet(int $id): static
    {
        $this->body = ['id' => $id, 'items' => [['id' => 7], ['id' => 8]]];

        return $this;
    }
}

$resource->get('app://self/order?id=1#link=self:payment');           // GET app://self/payment?id=1（body の id で埋める）
$resource->get('app://self/order?id=1#link=self:payment?card=1234'); // GET app://self/payment?id=1&card=1234（card を足す）
$resource->get('app://self/order?id=1#link=self:item?id=8');         // GET app://self/item?id=8（id を 8 に上書き）
```

body の値で埋まるのは最上位の値だけです。1 件を選ぶときは `self:item?id=8` のようにリンクのクエリーで渡します。

- リンクは `#[Link]` の `method` によらず GET で辿ります。
- rel に使える文字は `A-Z a-z 0-9 _ -` です。
- リンクのクエリーは `'#link=self:search?' . http_build_query(['tags' => ['php', 'bear']])` のように書きます。crawl リンクにはクエリーを付けられません。
- `#[Link]` の href はフラグメント（`#top`・`{#var}`）を持てません。

### HATEOAS アプリケーション状態のエンジンとしてのハイパーメディア

リソースはクライアントの次の動作をハイパーリンクにして、クライアントはそのリンクを辿りアプリケーションの状態を変更します。
例えば注文リソースに **POST** して注文を作成、その注文の状態から支払リソースに **PUT**して支払を行います。

Order リソース
```php
#[Link(rel: 'payment', href: 'app://self/payment{?order_id, credit_card_number, expires, name, amount}', method: 'put')]
public function onPost($drink)
```

クライアントコード
```php
    $order = $resource
        ->post
        ->uri('app://self/order')
        ->withQuery(['drink' => 'latte'])
        ->eager
        ->request();

    $payment = [
        'credit_card_number' => '123456789',
        'expires' => '07/07',
        'name' => 'Koriym',
        'amount' => '4.00'
    ];

    // then use hyper link to pay
    $response = $resource->href('payment', $payment);
    
    echo $response->code; // 201
```

支払の方法は注文リソースがハイパーリンクと提供しています。
支払と注文の関係が変更されてもクライアントコードに変更はありません。
HATEOAS について詳しくは[How to GET a Cup of Coffee](http://www.infoq.com/articles/webber-rest-workflow)をご覧ください。

### Link ヘッダー

rel が `prefetch`・`canonical`・`next`・`prev`・`first`・`last` のリンクは、`onGet()` が 200 を返すとき `Link` ヘッダーにも出力されます。`prefetch` は CDN のエッジがキャッシュを温めるのに、`next` は API のクライアントがページをたどるのに使えます。

```php
#[Link(rel: 'next', href: '/articles?page={next}')]
#[Link(rel: 'prefetch', href: '/article/{top_id}')]
public function onGet(int $page = 1): static
```

```
Link: </articles?page=2>; rel="next", </article/43>; rel="prefetch"
```

出力するのは、変数がすべて body にあり、href が `/` で始まるパスか `http(s)://` の URL になるリンクだけです。`prefetch` は最大 5 件です。

### リソース表現

リソースはそれぞれ表現のためのリソースレンダラーを持っています。
文字列評価されるとリソースはインジェクトされたリソースレンダラーを使ってリソース表現になります。

```php
echo $user;

// {
//     "name": "Aramis",
//     "age": 16,
//     "blog_id": 1
// }
```
このときの`$user`はレンダラーが内蔵された`ResourceObject`リソースオブジェクトです。
配列やオブジェクトとしても取り扱うことができます。

```php

echo $user['name'];

// Aramis

echo $user->onGet(2);

// {
//     "name": "Yumi",
//     "age": 15,
//     "blog_id": 2
// }
```

### 遅延評価

```php
$user = $resource
  ->get
  ->uri('app://self/user')
  ->withQuery(['id' => 1])
  ->request();

$templateEngine->assign('user', $user);
```

`eager`のない`request()`ではリソースリクエストの結果ではなく、リクエストオブジェクトが取得できます。
テンプレートエンジンにアサインするとテンプレートにリソースリクエスト`{$user}`が現れたタイミングで`リソースリクエスト`と`リソースレンダリング`を行い文字列表現になります。
リソース表現はAPI用の他にも、テンプレートエンジンを用いてHTMLにする事もできます。

## JSON Schema バリデーション

`#[JsonSchema]` 属性でリソースのリクエストパラメータ・レスポンスボディを JSON Schema で検証できます。
スキーマディレクトリと検証ディレクトリを指定して `JsonSchemaModule` をインストールします:

```php
$module->install(new JsonSchemaModule(
    __DIR__ . '/var/json_schema',    // レスポンスボディ用スキーマ
    __DIR__ . '/var/json_validate',  // リクエストパラメータ用スキーマ
));
```

```php
class User extends ResourceObject
{
    #[JsonSchema(schema: 'user.json', params: 'user.get.json')]
    public function onGet(int $age, string $gender = 'male'): static
    {
        $this->body = ['name' => ['firstName' => 'mucha'], 'age' => $age];

        return $this;
    }
}
```

検証に失敗すると `JsonSchemaException` が投げられます。例外は従来のフラットな
メッセージ文字列に加えて、型付きの `JsonSchemaErrors` コレクションを保持するため、
validator を再実行することなくフィールド単位のエラーレスポンスを組み立てられます:

```php
use BEAR\Resource\Exception\JsonSchemaException;

try {
    $ro->onGet(10); // age が minimum:20 未満
} catch (JsonSchemaException $e) {
    $errors = $e->getErrors();          // JsonSchemaErrors (Countable, IteratorAggregate)
    $errors->hasErrors();               // true
    count($errors);                     // 1
    foreach ($errors as $error) {
        $error->property;               // 'age'
        $error->pointer;                // '/age'
        $error->message;                // 'Must have a minimum value of 20'
        $error->constraint->name;       // 'minimum'
        $error->constraint->params;     // ['minimum' => 20]
    }
    $errors->byProperty();              // ['age' => [JsonSchemaError, ...]]
}
```

### カスタムエラーメッセージテンプレート

テンプレートは PHP ではなく **スキーマ側** に置きます (ajv-errors の `errorMessage`)。
`JsonSchemaError::render()` は `{key}` プレースホルダーをエラーのデータで補間します:

```json
// user.get.json
{
  "type": "object",
  "properties": {
    "age": {
      "type": "integer", "minimum": 20,
      "errorMessage": { "minimum": "年齢は{minimum}歳以上である必要があります" }
    }
  }
}
```

```php
$tpl = $schemaErrorMessages[$error->property][$error->constraint->name];
$error->render($tpl); // '年齢は20歳以上である必要があります'
```

利用可能なプレースホルダー: `{property}` / `{pointer}` / `{message}` と、
`$error->constraint->params` の全キー。未定義のプレースホルダーはそのまま残ります。

連結された 1 つの文字列が欲しいときは `$errors->format()`:

```php
$errors->format();                            // 'minimum is 20\nis required\n'
$errors->format("<li>{property}: {message}</li>\n");
// '<li>age: minimum is 20</li>\n<li>name: is required</li>\n'
```

先頭の `JsonSchemaError` だけ欲しい場合は `$errors->first()` (空のときは `null`)。

スキーマが ajv-errors 風の `errorMessage` でカスタムメッセージを持つ場合、
マッパーがそれをレンダリングして `$error->message` にセットし、
`$error->isCustomMessage = true` を立てます。validator 本来の英語メッセージは
`$error->rawMessage` に保持されるので、ログやデバッグ用には rawMessage を
使えます。

### リクエスト/レスポンスの区別

```php
try {
    $resource->get('app://self/user', ['id' => 'not-an-int']);
} catch (JsonSchemaRequestException $e) {   // リクエスト検証失敗 (4xx)
} catch (JsonSchemaResponseException $e) {  // レスポンス検証失敗 (5xx)
}
```

どちらも `JsonSchemaException` のサブクラス — 親を catch すれば両方マッチ。

### カスタムハンドラ

独自の `JsonSchemaExceptionHandlerInterface` /
`JsonSchemaRequestExceptionHandlerInterface` を束縛することで、検証失敗を
422 レスポンスや構造化 JSON エラーボディに整形できます。ハンドラはそれぞれ
の役割に対応する concrete subclass (`JsonSchemaResponseException` /
`JsonSchemaRequestException`) を受け取るので、`$e->getErrors()` が構造化エラー
情報の唯一の真実の情報源 (single source of truth) になります。

### 検証エンジン

既定のエンジンは justinrainbow/json-schema です。PHP 拡張 `corvus_json_schema`
（`pie install corvus-dotnet/corvus-json-schema`）で検証するには `CorvusEngine::class`
を渡します。拡張が読み込まれていなければ `JsonSchemaEngineUnavailableException` を投げます。

```php
use BEAR\Resource\JsonSchema\Corvus\CorvusEngine;

$module->install(new JsonSchemaModule($schemaDir, $validateDir, engine: CorvusEngine::class));
```

- 各スキーマファイルは `$schema` で宣言した draft（draft-04〜2020-12）に従います。
  `$schema` のないファイルは draft-07 として読みます。そのファイルが draft-04 の真偽値の
  `exclusiveMinimum` / `exclusiveMaximum` を使っていれば `UnsupportedSchemaException` を投げます。
- 文字列のリクエスト引数は、トップレベルのプロパティが宣言する integer・number・boolean に
  変換します。収まらない値（整数の桁あふれ、無限大になる数、前後の空白）は文字列のまま残り、型エラーになります。
- エラーは justinrainbow の制約名と params で返します。失敗したスキーマの位置を確定できないとき
  （ファイル以外を指す `$id` の下の相対 `$ref`、ファイルをまたぐ `$dynamicRef`・`$recursiveRef`、
  自分の `$schema` を持つ埋め込みリソース、2 つのキーワードで付けられた同名のアンカー、
  `$id` を持つ注釈の中を通る `$ref` のポインタ）は、params を空にし、メッセージは Corvus のものを使います。
  このときリクエスト引数は変換しません。
- コンパイルしたスキーマはプロセスごとに保持し、スキーマファイルか参照先のファイルの
  更新時刻またはサイズが変わると作り直します。
- `$ref` はプロセスが読めるどのファイルにも届きます。信頼できるスキーマを使ってください。

## 埋め込みリソース

`#[Embed]` 属性で他のリソースを自身のリソースに埋め込めます。`HTML`の`<img src="image_url">`や`<iframe src="content_url">`と同じ様に`src`で埋め込むリソースを指定します。

```php
class News extends ResourceObject
{
    #[Embed(rel: 'weather', src: 'app://self/weather/today')]
    public function onGet(): static
    {
        $this->body = [
            'headline' => '...',
            'sports' => '...',
        ];
        
        return $this;
    }
}
```

このNewsリソースでは`headline`と`sports`と同様に`weather`というリソースのリクエストを埋め込みます。

### リソースレイアウト

`AbstractResourceLayout` を継承したクラス属性の `EMBED` 定数で、リソースのレイアウトを宣言します。レイアウトとは、ヘッダーやフッターのように body の最上位に置く部品のことです。部品は `#[Embed]` と同じように `onGet()` の実行前に body に置かれ、各 `src` は `onGet()` の引数で展開されます。

```php
use Attribute;
use BEAR\Resource\Annotation\AbstractResourceLayout;
use BEAR\Resource\ResourceObject;

#[Attribute(Attribute::TARGET_CLASS)]
final class ContentPage extends AbstractResourceLayout
{
    /** @var array<string, string> */
    public const EMBED = ['footer' => 'page://self/footer{?id}'];
}

#[ContentPage]
class Article extends ResourceObject
{
    public function onGet(string $id): static
    {
        return $this;
    }
}
```

テンプレートは body にある部品を出力するだけで、部品を自分で取得しません。

1 つのリソースが持てるレイアウトは 1 つです。レイアウトの属性を 2 つ付けたクラスや、自分の `EMBED` を宣言していないレイアウトを付けたクラスに GET リクエストすると、`ResourceLayoutException` が投げられます。複数のレイアウトで部品を共有するときは、属性を重ねずに、定数を組み合わせます。

```php
#[Attribute(Attribute::TARGET_CLASS)]
final class CollectionPage extends AbstractResourceLayout
{
    /** @var array<string, string> */
    public const EMBED = [...ContentPage::EMBED, 'search' => 'page://self/search{?q}'];
}
```

レイアウトとメソッドの `#[Embed]` が同じ rel を宣言すると、`ResourceLayoutException` になります。PHP のクラス属性は継承されないので、レイアウトもサブクラスには引き継がれません。

### HAL (Hypertext Application Language)

HAL Moduleを使うとリソース表現が[HAL](http://stateless.co/hal_specification.html)になります。リソースに埋め込まれたリクエストはHALでも埋め込みリソースとして評価されます。

```php
    // create resource client with HalModule
    $resource = Injector::create([new ResourceModule('MyVendor\MyApp'), new HalModule])->getInstance('BEAR\Resource\ResourceInterface');
    // request
    $news = $resource
        ->get
        ->uri('app://self/news')
        ->withQuery(['date' => 'today'])
        ->request();
    // output
    echo $news . PHP_EOL;

```

結果

```javascript
{
    "headline": "40th anniversary of Rubik's Cube invention.",
    "sports": "Pieter Weening wins Giro d'Italia.",
    "_links": {
        "self": {
            "href": "/api/news?date=today"
        }
    },
    "_embedded": {
        "weather": [
            {
                "today": "the weather of today is sunny",
                "_links": {
                    "self": {
                        "href": "/api/weather?date=today"
                    },
                    "tomorrow": {
                        "href": "/api/weather/tomorrow"
                    }
                }
            }
        ]
    }
}

```

`HalLinker::link()` は rel の href と title を、配列の body で HAL の `_links` と同じ値で返します。テンプレートで `<a href>` を組み立てるときに使います。body の `_links[rel]` があれば、メソッドが宣言していない rel でもそれを先に使い、なければ `#[Link]` を使います。どちらにもない rel は `LinkException` になります。body にない変数は RFC 6570 のとおり省かれます。title は body のリンクを使うときは body の `_links[rel]['title']`、そうでなければ `#[Link]` の title です。どちらにもなければ `''` で、HAL では `title` が省かれます。

```php
// onGet に #[Link(rel: 'next', href: '/posts{?page}', title: 'Next page')]、body は ['page' => 2]
$halLinker->link($ro, 'next'); // ['href' => '/posts?page=2', 'title' => 'Next page']。page がなければ href は "/posts"
```

`ResourceLinks` はそのリンクを rel ごとにテンプレートへ渡します。読み取り専用で、リソースがリンクしていない rel を読むと `LinkException` になります。

```php
$link = new ResourceLinks($ro, $halLinker);
$link['next']; // ['href' => '/posts?page=2', 'title' => 'Next page']
```

```twig
<a href="{{ _link.next.href }}" title="{{ _link.next.title }}">Next</a>
```

`isset()` はどの rel でも true です。そのため Twig の `_link.prev is defined` は、リソースがリンクしていない rel でも true です。そうした rel で `LinkException` になるのは、値を読む書き方です（`_link.prev.href`、`_link.prev ?? 'x'`、`_link.prev|default('x')`、`{% if _link.prev %}`）。`#[Link]` の rel は常にあります。応答によって body の `_links` に足したり足さなかったりするリンクは、body で確かめます（Twig では `_ro.body._links.next is defined`）。この判定が見るのは body が足したリンクだけで、`#[Link]` でだけ宣言した rel では false になります。

## リソース表現

`ResourceObject` を文字列評価するとリソース表現（リプレゼンテーション）が取得できます。

```php
$userView = (string) $resource->get('app://self/user?id=1');
echo $userView; // get JSON
```

レンダラーを変えて、リソースを他のメディアタイプで表現する事ができます。通常はDIでレンダラーを依存として注入します。

```php
class User extends ResourceObject
{
    public function __construct()
    {
        $this->setRenderer(new class implements RenderInterface{
            public function render(ResourceObject $ro)
            {
                $ro->headers['content-type'] = 'application/json';
                $ro->view = json_encode($ro->body);

                return $ro->view;
            }
        });
    }
}
```

## 転送

REST は representational state "transfer" の略です。 `ResourceObject`の`transfer()` メソッドでリソースをクライアントに出力します。

```php
$user = $resource->get('app://self/user?id=1');
$user->transfer(new class implements TransferInterface {
	public function __invoke(ResourceObject $ro, array $server)
	{
	    foreach ($ro->headers as $label => $value) {
	        header("{$label}: {$value}", false);
	    }
	    http_response_code($ro->code);
	    echo $ro->view;
	}
);
```

## インストール

```javascript
composer require bear/resource ^1.10
```

## A Resource Oriented Framework

__BEAR.Sunday__ はリソース指向のフレームワークです。BEAR.Resourceに Webでの振る舞いやアプリケーションスタックの機能を、
Google GuiceスタイルのDI/AOPシステムの[Ray](https://github.com/koriym/Ray.Di)で追加してフルスタックのWebアプリケーションフレームワークとして機能します。
[BEAR.Sunday GitHub](https://github.com/koriym/BEAR.Sunday)をご覧下さい。

## See Also

 * [BEAR.Async](https://github.com/bearsunday/BEAR.Async) - BEAR.Resourceの非同期・コルーチン統合です。
 * [BEAR.QueryRepository](https://github.com/bearsunday/BEAR.QueryRepository) - 読み込みと書き込みのレポジトリを分離します。
 * [Ray.WebParamModule](https://github.com/ray-di/Ray.WebParamModule) - Webコンテキストをパラメーターにバインドします。
 
## Testing BEAR.Resource

以下はインストールしてテスト実行するための手順です。

```
composer create-project bear/resource BEAR.Resource
cd BEAR.Resource
./vendor/bin/phpunit
php demo/run.php
```
