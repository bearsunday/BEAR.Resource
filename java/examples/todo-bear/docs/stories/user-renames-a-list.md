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

1. Open: `/todos`
    - listId: 7
1. **Rename the list** `doRenameList` Rename the list
    - List Name: Later

**Checked at the end**: /todos `200`

| Item | Value |
| --- | --- |
| listId | 7 |
| listName | Later |

<details open><summary>Screen Log (2)</summary>

<p align="center"><code>TodoList</code>: Todo List</p>

<details open><summary>The words on the screen</summary>

```text
Todo
My Lists
Someday
All Open Done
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

<p align="center"><code>TodoList</code>: Todo List</p>

<details open><summary>The words on the screen</summary>

```text
Todo
My Lists
Later
All Open Done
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
