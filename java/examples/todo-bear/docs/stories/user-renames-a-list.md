---
title: "User renames a list"
generator: bear-story-docs
---

[Story Docs](index.md) · [Rules](rules.md)

# User renames a list

The user renames the list "Someday" to "Later".

**Rules it checks**

None.

**Steps**

1. Open: **Someday** `/todos`
    - listId: 7
1. **Rename the list** `doRenameList`
    - List Name: Later

**Checked at the end**: /todos `200`

| Item | Value | On the screen |
| --- | --- | --- |
| listId | 7 |  |
| listName | Later | Later |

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

<p align="center"><b>Later</b> <code>TodoList</code></p>

<details open><summary>The words on the screen</summary>

```text
Todo (/lists)
My Lists (/lists)
Later
All (/todos?listId=7) Open (/todos?listId=7&done=0) Done (/todos?listId=7&done=1)
Todo Title []
Note
Due Date []
Priority low * normal high
Add a todo
1 / 1
Clear completed todos
List Name [Later]
Rename the list
Delete the list
```

</details>

</details>

**Story URI**

```text
app://self/todos?listId=7#link=self:doRenameList?listName=Later
```
