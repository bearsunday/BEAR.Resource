---
title: "User cannot open a deleted todo"
generator: bear-story-docs
---

[Story Docs](index.md) · [Rules](rules.md)

# User cannot open a deleted todo

Opening a deleted todo again gives 404.

**Rules it checks**

- [A deleted todo cannot be restored.](rules.md#a-deleted-todo-cannot-be-restored)

**Steps**

1. Open: **Work** `/todos`
    - listId: 1
1. **Send the estimate** `goTodo`
1. **Delete the todo** `doDeleteTodo`
1. **Prepare for the interview** `goTodo`
    - todoId: d447aebc-2c14-4666-9879-41d2f4d6914a

**Checked at the end**: /todo `404`

| Item | Value | On the screen |
| --- | --- | --- |
| message | Todo not found |  |

<details open><summary>Screen Log (4)</summary>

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

<p align="center">↓ <b>Send the estimate</b> <code>goTodo</code></p>

<p align="center"><b>Send the estimate</b> <code>Todo</code></p>

<details open><summary>The words on the screen</summary>

```text
Todo (/lists)
Todo List (/todos?listId=1)
Send the estimate
Note
Do it in the morning
Due Date
2026-01-05
Priority
normal
Done Flag
open
Complete
Todo Title [Send the estimate]
Note Do it in the morning
Due Date [2026-01-05]
Priority low * normal high
Edit the todo
Delete the todo
```

</details>

<p align="center">↓ <b>Delete the todo</b> <code>doDeleteTodo</code></p>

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
done Write the weekly report (2) 2026-02-06 normal
Reopen
1 / 2 Next (/todos?listId=1&done=&page=2)
Clear completed todos
List Name [Work]
Rename the list
Delete the list
```

</details>

<p align="center">↓ <b>Prepare for the interview</b> <code>goTodo</code></p>

<p align="center"><b>Todo</b> <code>Todo</code> <code>404</code></p>

<details open><summary>The words on the screen</summary>

```text
Todo (/lists)
Todo not found
See my lists (/lists)
```

</details>

</details>

**Story URI**

```text
app://self/todos?listId=1#link=self:goTodo?todoId=d447aebc-2c14-4666-9879-41d2f4d6914a,self:doDeleteTodo,self:goTodo?todoId=d447aebc-2c14-4666-9879-41d2f4d6914a
```
