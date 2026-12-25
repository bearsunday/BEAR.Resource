# 開発に加わる

JDK 21 以上、PHP 8.2 以上、Composer が要ります。Maven は `./mvnw` が取ってきます。

```bash
export LC_ALL=C.UTF-8
composer install -d tools/stree
./mvnw verify
```

- ロケールが UTF-8 でないと、日本語の名前のファイルがビルドから黙って落ちます。
- `kata/` の正解（ストーリー、golden、SQL、JSON Schema、見本データ）は写しです。一致しないときは、正解ではなく Java を直します。
- 書き方は [`kata.md`](kata.md) に合わせます。直した不具合には、直す前に落ちるテストを付けます。
- 素材を写したときは、出典と license を [`NOTICE`](NOTICE) に足します。

## 版を出す

配布するのは、自分の `pom.xml` に `<maven.deploy.skip>false</maven.deploy.skip>` と書いたモジュールだけです。例のアプリは、配布されません。親を持たない例（`examples/plain`）には、`<maven.deploy.skip>true</maven.deploy.skip>` が要ります。

1. 版を変える。`pom.xml` は、親を持たないモジュールも含めて、まとめて変わる。

   ```bash
   ./mvnw versions:set -DnewVersion=0.1.0-alpha -DprocessAllModules -DgenerateBackupPoms=false
   grep -rl --include='*.md' --exclude=CONTRIBUTING.md '0\.1\.0-SNAPSHOT' . | xargs sed -i 's/0\.1\.0-SNAPSHOT/0.1.0-alpha/g'
   ```

2. `CHANGELOG.md` に日付を入れる。
3. 確かめて、手元のディレクトリに配布物を作る。

   ```bash
   ./mvnw verify
   ./mvnw -Prelease -DskipTests -DaltDeploymentRepository=local::file:/tmp/bear-dist deploy
   ```

   `/tmp/bear-dist` にあるのは、ライブラリのモジュールだけで、それぞれに jar、sources、javadoc、親を持たない pom がある。

Maven Central に出す設定（namespace の確認、GPG の署名、`central-publishing-maven-plugin`）は、まだありません。
