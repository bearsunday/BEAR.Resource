---
title: "Story Docs"
generator: bear-story-docs
---

# Story Docs

**[決まりの一覧](rules.md)** (44)

- ストーリーで確かめる: 35
- [テストだけで確かめる](rules.md#tested): 8
- [**確かめるものが無い**](rules.md#unchecked): 1

**ストーリー** (60)

- 通った: 60
- 失敗した: 0
- 実行していない: 0
- 画面が無く、API で確かめた: 27
- [**決まりに結ばれていない**](rules.md#unruled): 14

**遷移** (16)

- [**たどられていない**](#unfollowed): 0
- [**設計と違う**](#differences): 8

| ストーリー | 通った道 |
| --- | --- |
| **申請者として、稟議を下書きしたい。提出前に内容を固めるため。** | |
| [申請者が稟議を下書きとして書き留める](申請者が稟議を下書きとして書き留める.md) | /requests<br>/request `200` |
| [申請者は金額 0 円の下書きを書ける](申請者は金額-0-円の下書きを書ける.md) | /requests<br>/request `200` |
| [承認者も申請者として稟議を書ける](承認者も申請者として稟議を書ける.md) | /requests<br>/request `200` |
| **申請者として、下書きの内容を直したい。提出前に誤りを正すため。** | |
| [申請者が下書きの題名だけを直す](申請者が下書きの題名だけを直す.md) | /request<br>/request-edit (1)<br>/request `200` |
| [申請者は差し戻された稟議を直せる](申請者は差し戻された稟議を直せる.md) | /request<br>/request-edit (1)<br>/request `200` |
| [申請者は提出済みの稟議を直せない](申請者は提出済みの稟議を直せない.md) | /request<br>/request-edit `409` |
| [申請者は承認済みの稟議を直せない](申請者は承認済みの稟議を直せない.md) | /request<br>/request-edit `409` |
| [申請者は却下された稟議を直せない](申請者は却下された稟議を直せない.md) | /request<br>/request-edit `409` |
| [申請者は取り下げた稟議を直せない](申請者は取り下げた稟議を直せない.md) | /request<br>/request-edit `409` |
| [別の申請者は他人の稟議を直せない](別の申請者は他人の稟議を直せない.md) | /request<br>/request-edit `404` |
| **申請者として、稟議に資料を添えたい。判断する人が根拠を確かめられるようにするため。** | |
| [申請者が下書きに資料を添える](申請者が下書きに資料を添える.md) | /request<br>/request-attach (1)<br>/request `200` |
| [申請者が下書きに添えた資料を開く](申請者が下書きに添えた資料を開く.md) | /request<br>/attachment `200` |
| **申請者として、要らなくなった下書きを捨てたい。一覧を整理するため。** | |
| [申請者が要らなくなった下書きを捨てる](申請者が要らなくなった下書きを捨てる.md) | /request<br>/request-discard (1)<br>/requests `200` |
| [申請者は捨てた下書きを開けない](申請者は捨てた下書きを開けない.md) | /request<br>/request-discard (2)<br>/request `404` |
| [申請者は提出した稟議を捨てられない](申請者は提出した稟議を捨てられない.md) | /request<br>/request-discard `409` |
| **申請者として、稟議を提出したい。承認者に判断してもらうため。** | |
| [申請者が下書きを提出する](申請者が下書きを提出する.md) | /request<br>/request-submit (1)<br>/request `200` |
| [申請者が差し戻された稟議を出し直す](申請者が差し戻された稟議を出し直す.md) | /request<br>/request-submit (1)<br>/request `200` |
| [申請者は提出済みの稟議を提出し直しても提出日時が変わらない](申請者は提出済みの稟議を提出し直しても提出日時が変わらない.md) | /request<br>/request-submit (1)<br>/request `200` |
| [申請者は承認済みの稟議を提出できない](申請者は承認済みの稟議を提出できない.md) | /request<br>/request-submit `409` |
| **申請者として、提出した稟議を取り下げたい。誤った内容のまま判断されないため。** | |
| [申請者が提出した稟議を取り下げる](申請者が提出した稟議を取り下げる.md) | /request<br>/request-withdraw (1)<br>/request `200` |
| [申請者が差し戻された稟議を取り下げる](申請者が差し戻された稟議を取り下げる.md) | /request<br>/request-withdraw (1)<br>/request `200` |
| [申請者は取り下げた稟議を自分の一覧で見られる](申請者は取り下げた稟議を自分の一覧で見られる.md) | /request<br>/request-withdraw (2)<br>/requests `200` |
| [申請者は取り下げた稟議を出し直せない](申請者は取り下げた稟議を出し直せない.md) | /request<br>/request-submit `409` |
| [申請者は取り下げ済みの稟議にもう一度取り下げても結果が同じ](申請者は取り下げ済みの稟議にもう一度取り下げても結果が同じ.md) | /request<br>/request-withdraw (1)<br>/request `200` |
| [申請者は承認された稟議を取り下げられない](申請者は承認された稟議を取り下げられない.md) | /request<br>/request-withdraw `409` |
| [申請者は却下された稟議を取り下げられない](申請者は却下された稟議を取り下げられない.md) | /request<br>/request-withdraw `409` |
| [申請者は下書きを取り下げられない](申請者は下書きを取り下げられない.md) | /request<br>/request-withdraw `409` |
| **申請者として、自分の申請がいまどうなっているかを見たい。どれが止まっているかを知るため。** | |
| [申請者が自分の稟議の一覧を見る](申請者が自分の稟議の一覧を見る.md) | /requests `200` |
| [申請者が自分の稟議の 2 ページ目を見る](申請者が自分の稟議の-2-ページ目を見る.md) | /requests `200` |
| [申請者が存在しないページを開くと最後のページが出る](申請者が存在しないページを開くと最後のページが出る.md) | /requests `200` |
| [稟議のない申請者の一覧は空になる](稟議のない申請者の一覧は空になる.md) | /requests `200` |
| [申請者は却下された稟議を開いて理由を見る](申請者は却下された稟議を開いて理由を見る.md) | /requests<br>/request `200` |
| [申請者は差し戻された稟議を開いて理由を見る](申請者は差し戻された稟議を開いて理由を見る.md) | /requests<br>/request `200` |
| [別の申請者は他人の稟議を開けない](別の申請者は他人の稟議を開けない.md) | /request `404` |
| **承認者として、自分が判断すべき申請をまとめて見たい。判断を漏らさないため。** | |
| [承認者が判断待ちの稟議を古い順に見る](承認者が判断待ちの稟議を古い順に見る.md) | /inbox `200` |
| [承認者が自分の稟議の一覧から承認待ちの一覧へ移る](承認者が自分の稟議の一覧から承認待ちの一覧へ移る.md) | /requests<br>/inbox `200` |
| [承認者が判断待ちの 2 ページ目を見る](承認者が判断待ちの-2-ページ目を見る.md) | /inbox `200` |
| [承認者が存在しないページを開くと最後のページが出る](承認者が存在しないページを開くと最後のページが出る.md) | /inbox `200` |
| [承認者でない人は判断待ちの一覧を開けない](承認者でない人は判断待ちの一覧を開けない.md) | /inbox `403` |
| **承認者として、申請の内容を確かめたい。金額を見誤ったまま判断しないため。** | |
| [承認者が判断待ちの稟議を開いて内容を確かめる](承認者が判断待ちの稟議を開いて内容を確かめる.md) | /inbox<br>/review `200` |
| [承認者は添えられた資料を開ける](承認者は添えられた資料を開ける.md) | /review<br>/attachment `200` |
| [承認者は判断待ちの他人の稟議を開ける](承認者は判断待ちの他人の稟議を開ける.md) | /request `200` |
| [承認者は判断待ちでない他人の稟議を開けない](承認者は判断待ちでない他人の稟議を開けない.md) | /request `404` |
| [承認者は自分の稟議を確かめられない](承認者は自分の稟議を確かめられない.md) | /review `404` |
| [承認者は下書きの稟議を確かめられない](承認者は下書きの稟議を確かめられない.md) | /review `404` |
| [承認者は承認済みの稟議を確かめられない](承認者は承認済みの稟議を確かめられない.md) | /review `404` |
| [承認者でない人は稟議を確かめる画面を開けない](承認者でない人は稟議を確かめる画面を開けない.md) | /review `403` |
| **承認者として、確かめた申請を承認したい。申請者が先に進めるようにするため。** | |
| [承認者が承認の前に題名と金額を見直す](承認者が承認の前に題名と金額を見直す.md) | /review<br>/approve-confirm `200` |
| [承認者が確かめた稟議を承認する](承認者が確かめた稟議を承認する.md) | /review<br>/approve-confirm (2)<br>/inbox `200` |
| [承認者がコメントなしで承認する](承認者がコメントなしで承認する.md) | /review<br>/approve-confirm (2)<br>/inbox `200` |
| [承認者は確かめたあとに出し直された稟議を承認の確認に進めない](承認者は確かめたあとに出し直された稟議を承認の確認に進めない.md) | /approve-confirm `409` |
| **承認者として、認められない申請を却下したい。通らないと申請者に分かるようにするため。** | |
| [承認者が認められない稟議を却下する](承認者が認められない稟議を却下する.md) | /review<br>/request-reject (1)<br>/inbox `200` |
| [申請者は却下された稟議を出し直せない](申請者は却下された稟議を出し直せない.md) | /request<br>/request-submit `409` |
| [承認者は確かめたあとに出し直された稟議を判断できない](承認者は確かめたあとに出し直された稟議を判断できない.md) | /review<br>/request-reject `409` |
| **承認者として、直せば通る申請を理由を添えて差し戻したい。申請者が次に何をすべきか分かるようにするため。** | |
| [承認者が直せば通る稟議を差し戻す](承認者が直せば通る稟議を差し戻す.md) | /review<br>/request-return (1)<br>/inbox `200` |
| **申請者・承認者として、誰がいつ何を決めたかを見たい。後から経緯を説明できるようにするため。** | |
| [申請者は自分の稟議の履歴を見る](申請者は自分の稟議の履歴を見る.md) | /request<br>/request-history `200` |
| [承認者は判断待ちの稟議の履歴を見られる](承認者は判断待ちの稟議の履歴を見られる.md) | /review<br>/request-history `200` |
| [履歴から稟議に戻る](履歴から稟議に戻る.md) | /request<br>/request-history (1)<br>/request `200` |
| [承認者は判断待ちでない他人の稟議の履歴を見られない](承認者は判断待ちでない他人の稟議の履歴を見られない.md) | /request-history `404` |
| [申請者は他人の稟議の履歴を見られない](申請者は他人の稟議の履歴を見られない.md) | /request-history `404` |

<a id="everywhere"></a>

## どの画面にもある言葉

ストーリーのページには、これと違う画面のときだけ書く。

**山田花子（申請者）**

```text
稟議 (/requests)
山田花子
ログアウト
```

**渡辺真由（申請者）**

```text
稟議 (/requests)
渡辺真由
ログアウト
```

**佐藤太郎（承認者）**

```text
稟議 (/requests)
佐藤太郎
ログアウト
```

<a id="unfollowed"></a>

## たどられていない遷移 (0)


<a id="differences"></a>

## 設計と違う所 (8)

- MyRequestList has empty, and requestList.json does not<br>わざと: A sentence of the screen; the API answers an empty list
- Request has attachment, and request.json does not<br>わざと: The design has one attachment and the application has a list of them
- request.json has fileName, and Request does not<br>わざと: The design forgot it
- request.json has mediaType, and Request does not<br>わざと: The design forgot it
- ApprovalInbox has empty, and approvalInbox.json does not<br>わざと: A sentence of the screen; the API answers an empty list
- Review has attachment, and review.json does not<br>わざと: The design has one attachment and the application has a list of them
- review.json has fileName, and Review does not<br>わざと: The design forgot it
- review.json has mediaType, and Review does not<br>わざと: The design forgot it
