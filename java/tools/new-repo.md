# `java/` を独立したリポジトリに移す

BEAR.Resource の `java/` を、履歴ごと `BEAR.Resource-Java` の根に移す手順です。移し終えたら、このファイルは消します。

## 1. 切り出す

すべての変更を commit したあと、BEAR.Resource の clone で実行します。`<branch>` は `java/` のあるブランチです。

```bash
git subtree split --prefix=java -b java-only <branch>

git init -b main ../BEAR.Resource-Java
cd ../BEAR.Resource-Java
git pull ../BEAR.Resource java-only
```

commit の著者、日付、message は残り、hash は変わります。`java/` を触っていない commit は入りません。

## 2. 確かめる

```bash
# 中身が同じ。2 行の hash が一致する
git rev-parse 'HEAD^{tree}'
git -C ../BEAR.Resource rev-parse '<branch>:java'

# 日本語の名前のファイルが、履歴ごとある
git -c core.quotePath=false log --oneline -- 'examples/approval/src/test/resources/kata/golden/履歴から稟議に戻る.stree.txt'

# 初めての人と同じ手順で通る
export LC_ALL=C.UTF-8
composer install -d tools/stree
./mvnw verify
git status --short   # 何も出ない
```

## 3. 直す

- `README.md`、`core/README.md`、`tutorial.md` にある「`java/`」は、このリポジトリの根を指す文に変える。
- 既定のブランチを `main` 以外にするなら、`.github/workflows/ci.yml` の `branches` を合わせる。
- この `tools/new-repo.md` を消す。

## 4. GitHub に出す

`bearsunday/BEAR.Resource-Java` を、README も license も無い空のリポジトリとして作ってから実行します。

```bash
git remote add origin git@github.com:bearsunday/BEAR.Resource-Java.git
git push -u origin main
```

CI が 2 つの JDK で通ることを見てから、BEAR.Resource のほうの `java/` を消し、`.gitattributes` の `/java export-ignore` も消します。
