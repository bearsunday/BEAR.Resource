---
title: "User cannot create two lists with the same name"
generator: bear-story-docs
---

[Story Docs](index.md) · [Rules](rules.md)

# User cannot create two lists with the same name

Creating a list with the existing name "Work" is refused with 409.

**Rules it checks**

- [Two lists cannot have the same name.](rules.md#two-lists-cannot-have-the-same-name)

**Steps**

1. Open: **My Lists** `/lists`
1. **Create a list** `doCreateList`
    - List Name: Work

**Checked at the end**: /lists `409`

| Item | Value | On the screen |
| --- | --- | --- |
| message | List name is already used |  |
| listName | Work |  |

<details open><summary>Screen Log (2)</summary>

<p align="center"><b>My Lists</b> <code>ListIndex</code></p>

<details open><summary>The words on the screen</summary>

```text
Todo (/lists)
My Lists
Work 18
Personal 7
Shopping 2
Reading 2
Trip prep 3
Moving 0
Someday 0
Ideas 0
List Name []
Create a list
```

</details>

<p align="center">↓ <b>Create a list</b> <code>doCreateList</code></p>

<p align="center"><b>Todo</b> <code>ListIndex</code> <code>409</code></p>

<details open><summary>The words on the screen</summary>

```text
Todo (/lists)
List name is already used
See my lists (/lists)
```

</details>

</details>

**Story URI**

```text
app://self/lists#link=self:doCreateList?listName=Work
```
