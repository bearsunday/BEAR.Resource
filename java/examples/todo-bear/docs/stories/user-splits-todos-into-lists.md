---
title: "User splits todos into lists"
generator: bear-story-docs
---

[Story Docs](index.md) · [Rules](rules.md)

# User splits todos into lists

The user creates a new list "Study" from the list of lists and goes back to the list of lists. The new list comes last with 0 open todos.

**Rules it checks**

None.

**Steps**

1. Open: **My Lists** `/lists`
1. **Create a list** `doCreateList`
    - List Name: Study
1. **My Lists** `goListIndex`

**Checked at the end**: /lists `200`

| Item | Value | On the screen |
| --- | --- | --- |
| lists.8.listName | Study |  |
| lists.8.openCount | 0 |  |

<details open><summary>Screen Log (3)</summary>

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

<p align="center"><b>Study</b> <code>TodoList</code></p>

<details open><summary>The words on the screen</summary>

```text
Todo (/lists)
My Lists (/lists)
Study
All (/todos?listId=9) Open (/todos?listId=9&done=0) Done (/todos?listId=9&done=1)
Todo Title []
Note
Due Date []
Priority low * normal high
Add a todo
1 / 1
Clear completed todos
List Name [Study]
Rename the list
Delete the list
```

</details>

<p align="center">↓ <b>My Lists</b> <code>goListIndex</code></p>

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
Study 0
List Name []
Create a list
```

</details>

</details>

**Story URI**

```text
app://self/lists#link=self:doCreateList?listName=Study,self:goListIndex
```
