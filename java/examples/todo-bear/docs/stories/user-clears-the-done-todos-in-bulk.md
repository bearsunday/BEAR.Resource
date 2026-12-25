---
title: "User clears the done todos in bulk"
generator: bear-story-docs
---

[Story Docs](index.md) · [Rules](rules.md)

# User clears the done todos in bulk

The user deletes the done todos of the list "Work" in bulk. Looking at only the done todos shows none.

**Rules it checks**

- [Clearing in bulk removes only the done todos of the open list. Other lists and todos that are not done stay.](rules.md#clearing-in-bulk-removes-only-the-done-todos-of-the-open-list-other-lists-and-todos-that-are-not-done-stay)

**Steps**

1. Open: **Work** `/todos`
    - listId: 1
1. **Clear completed todos** `doClearCompleted`
1. **Done** `goTodoList`

**Checked at the end**: /todos `200`

| Item | Value | On the screen |
| --- | --- | --- |
| listName | Work | Work |
| todos | \[\] |  |

<details open><summary>Screen Log (3)</summary>

<p align="center"><b>Work</b> <code>TodoList</code></p>

<details open><summary>The words on the screen</summary>

```text
Todo (/lists)
My Lists (/lists)
Work
All (/todos?listId=1) Open (/todos?listId=1&done=0) Done (/todos?listId=1&done=1)
Todo Title []
Note
Due Date []
Priority low * normal high
Add a todo
open Send the estimate 2026-01-05 normal
Complete
open Prepare for the interview 2026-01-05 normal
Complete
open Read through the contract 2026-01-05 normal
Complete
open Write up the meeting notes (2) 2026-01-10 high
Complete
open Reply to the review (2) 2026-01-11 normal
Complete
open Write the incident report 2026-01-12 normal
Complete
open Write the release notes 2026-01-18 normal
Complete
open Write the incident report (2) 2026-01-22 high
Complete
open Reply to the review 2026-01-23 normal
Complete
open Write the weekly report 2026-02-01 high
Complete
open Prepare for the interview (2) 2026-02-06 normal
Complete
open Book a meeting room 2026-02-06 normal
Complete
open File travel expenses 2026-02-08 normal
Complete
open Pull the monthly numbers normal
Complete
open Check the invoice normal
Complete
open Read through the contract (2) normal
Complete
open Pull the monthly numbers (2) high
Complete
open Check the invoice (2) normal
Complete
done Book a meeting room (2) 2026-01-11 normal
Reopen
done Write the release notes (2) 2026-01-22 high
Reopen
1 / 2 Next (/todos?listId=1&done=&page=2)
Clear completed todos
List Name [Work]
Rename the list
Delete the list
```

</details>

<p align="center">↓ <b>Clear completed todos</b> <code>doClearCompleted</code></p>

<p align="center"><b>Work</b> <code>TodoList</code></p>

<details open><summary>The words on the screen</summary>

```text
Todo (/lists)
My Lists (/lists)
Work
All (/todos?listId=1) Open (/todos?listId=1&done=0) Done (/todos?listId=1&done=1)
Todo Title []
Note
Due Date []
Priority low * normal high
Add a todo
open Send the estimate 2026-01-05 normal
Complete
open Prepare for the interview 2026-01-05 normal
Complete
open Read through the contract 2026-01-05 normal
Complete
open Write up the meeting notes (2) 2026-01-10 high
Complete
open Reply to the review (2) 2026-01-11 normal
Complete
open Write the incident report 2026-01-12 normal
Complete
open Write the release notes 2026-01-18 normal
Complete
open Write the incident report (2) 2026-01-22 high
Complete
open Reply to the review 2026-01-23 normal
Complete
open Write the weekly report 2026-02-01 high
Complete
open Prepare for the interview (2) 2026-02-06 normal
Complete
open Book a meeting room 2026-02-06 normal
Complete
open File travel expenses 2026-02-08 normal
Complete
open Pull the monthly numbers normal
Complete
open Check the invoice normal
Complete
open Read through the contract (2) normal
Complete
open Pull the monthly numbers (2) high
Complete
open Check the invoice (2) normal
Complete
1 / 1
Clear completed todos
List Name [Work]
Rename the list
Delete the list
```

</details>

<p align="center">↓ <b>Done</b> <code>goTodoList</code></p>

<p align="center"><b>Work</b> <code>TodoList</code></p>

<details open><summary>The words on the screen</summary>

```text
Todo (/lists)
My Lists (/lists)
Work
All (/todos?listId=1) Open (/todos?listId=1&done=0) Done (/todos?listId=1&done=1)
Todo Title []
Note
Due Date []
Priority low * normal high
Add a todo
1 / 1
Clear completed todos
List Name [Work]
Rename the list
Delete the list
```

</details>

</details>

**Story URI**

```text
app://self/todos?listId=1#link=self:doClearCompleted,self:goTodoList?done=1
```
