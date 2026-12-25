---
title: "User sees the todos that are not done first, nearest due date first"
generator: bear-story-docs
---

[Story Docs](index.md) · [Rules](rules.md)

# User sees the todos that are not done first, nearest due date first

The user opens the list "Work" from the list of lists. Open todos come in order of the nearest due date, those without a due date follow, and done todos come last.

**Rules it checks**

- [Todos that are not done come before todos that are done.](rules.md#todos-that-are-not-done-come-before-todos-that-are-done)
- [Within each side, todos are ordered by the nearest due date, and todos without a due date come last. The priority is not used for the order.](rules.md#within-each-side-todos-are-ordered-by-the-nearest-due-date-and-todos-without-a-due-date-come-last-the-priority-is-not-used-for-the-order)
- [A page shows at most 20 todos, and the rest go to the next page.](rules.md#a-page-shows-at-most-20-todos-and-the-rest-go-to-the-next-page)

**Steps**

1. Open: **My Lists** `/lists`
1. **Work** `goTodoList`

**Checked at the end**: /todos `200`

| Item | Value | On the screen |
| --- | --- | --- |
| listName | Work | Work |
| page | 1 | 1 |
| lastPage | 2 | 2 |
| todos.0.done | false |  |
| todos.0.dueDate | 2026-01-05 |  |
| todos.12.done | false |  |
| todos.12.dueDate | 2026-02-08 |  |
| todos.13.done | false |  |
| todos.13.dueDate | null |  |
| todos.17.done | false |  |
| todos.18.done | true |  |
| todos.18.dueDate | 2026-01-11 |  |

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

<p align="center">↓ <b>Work</b> <code>goTodoList</code></p>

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

</details>

**Story URI**

```text
app://self/lists#link=self:goTodoList?listId=1
```
