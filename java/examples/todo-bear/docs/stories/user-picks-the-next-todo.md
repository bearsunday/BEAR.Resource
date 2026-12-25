---
title: "User picks the next todo"
generator: bear-story-docs
---

[Story Docs](index.md) · [Rules](rules.md)

# User picks the next todo

The user looks at only the open todos of the list "Work" and opens the one with the nearest due date.

**Rules it checks**

None.

**Steps**

1. Open: **My Lists** `/lists`
1. **Work** `goTodoList`
    - done: 0
1. **Send the estimate** `goTodo`

**Checked at the end**: /todo `200`

| Item | Value | On the screen |
| --- | --- | --- |
| title | Send the estimate | Send the estimate |
| dueDate | 2026-01-05 | 2026-01-05 |
| done | false | open |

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
1 / 1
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

</details>

**Story URI**

```text
app://self/lists#link=self:goTodoList?listId=1&done=0,self:goTodo?todoId=d447aebc-2c14-4666-9879-41d2f4d6914a
```
