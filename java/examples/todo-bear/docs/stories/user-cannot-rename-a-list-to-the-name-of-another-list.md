---
title: "User cannot rename a list to the name of another list"
generator: bear-story-docs
---

[Story Docs](index.md) · [Rules](rules.md)

# User cannot rename a list to the name of another list

Renaming to the existing name "Work" is refused with 409.

**Rules it checks**

- [A list cannot be renamed to the name of another list. It can keep its current name.](rules.md#a-list-cannot-be-renamed-to-the-name-of-another-list-it-can-keep-its-current-name)

**Steps**

1. Open: **Someday** `/todos`
    - listId: 7
1. **Rename the list** `doRenameList`
    - List Name: Work

**Checked at the end**: /list-rename `409`

| Item | Value | On the screen |
| --- | --- | --- |
| message | List name is already used |  |
| listName | Work |  |

<details open><summary>Screen Log (2)</summary>

<p align="center"><b>Someday</b> <code>TodoList</code></p>

<details open><summary>The words on the screen</summary>

```text
Todo (/lists)
My Lists (/lists)
Someday
All (/todos?listId=7) Open (/todos?listId=7&done=0) Done (/todos?listId=7&done=1)
Todo Title []
Note
Due Date []
Priority low * normal high
Add a todo
1 / 1
Clear completed todos
List Name [Someday]
Rename the list
Delete the list
```

</details>

<p align="center">↓ <b>Rename the list</b> <code>doRenameList</code></p>

<p align="center"><b>Todo</b> <code>/list-rename</code> <code>409</code></p>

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
app://self/todos?listId=7#link=self:doRenameList?listName=Work
```
