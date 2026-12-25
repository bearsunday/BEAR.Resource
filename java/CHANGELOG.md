# 変更の記録

## 0.1.0-alpha（未公開）

最初のアルファ版。型の名前も、設定の名前も、まだ変わります。

- `bear-resource-core`: リソース、リンク、`@Embed`、`crawl`、クライアント。Spring に依存しない
- `bear-resource-spring-boot-starter`: `@ResourceUri` のクラスを Bean にし、起動時にリンクを検査する。HAL、Thymeleaf の画面、JSON Schema、Bean Validation、ファイルの受け渡し。断りを返した `@Transactional` のメソッドは、書いたものを戻す
- `bear-media-query`: インターフェイスと SQL ファイルを結ぶ
- `bear-resource-story`: ストーリーをたどり、終わりの状態と通った道を確かめる。Story Docs を作る
- `bear-resource-cache`: `@CacheableResource`、`@DependsOnResource`、`@Purge`、ETag と 304
