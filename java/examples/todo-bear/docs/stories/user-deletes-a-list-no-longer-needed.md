---
title: "User deletes a list no longer needed"
generator: bear-story-docs
---

[Story Docs](index.md) · [Rules](rules.md)

# User deletes a list no longer needed

The user deletes the list "Moving" and goes back to the list of lists. "Moving" is no longer listed.

**Rules it checks**

None.

**Steps**

1. Open: **Moving** `/todos`
    - listId: 6
1. **Delete the list** `doDeleteList`

**Checked at the end**: /lists `200`

| Item | Value | On the screen |
| --- | --- | --- |
| lists.4.listName | Trip prep |  |
| lists.5.listName | Someday |  |

<details open><summary>Screen Log (2)</summary>

<p align="center"><b>Moving</b> <code>TodoList</code></p>

<details open><summary>The words on the screen</summary>

```text
Todo (/lists)
My Lists (/lists)
Moving
All (/todos?listId=6) Open (/todos?listId=6&done=0) Done (/todos?listId=6&done=1)
Todo Title []
Note
Due Date []
Priority low * normal high
Add a todo
done File the change of address 2026-01-05 normal
Reopen
done Clear out the boxes normal
Reopen
1 / 1
Clear completed todos
List Name [Moving]
Rename the list
Delete the list
```

</details>

<p align="center">↓ <b>Delete the list</b> <code>doDeleteList</code></p>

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
Someday 0
Ideas 0
List Name []
Create a list
```

</details>

</details>

**Story URI**

```text
app://self/todos?listId=6#link=self:doDeleteList
```
