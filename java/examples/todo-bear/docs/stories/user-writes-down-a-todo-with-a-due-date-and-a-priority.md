---
title: "User writes down a todo with a due date and a priority"
generator: bear-story-docs
---

[Story Docs](index.md) · [Rules](rules.md)

# User writes down a todo with a due date and a priority

The user adds a todo with a due date and a priority to the list "Personal". The new todo is not done and shows the due date and the priority.

**Rules it checks**

- [The priority is one of low, normal and high, and it is normal if you do not choose one.](rules.md#the-priority-is-one-of-low-normal-and-high-and-it-is-normal-if-you-do-not-choose-one)
- [A new todo starts as not done.](rules.md#a-new-todo-starts-as-not-done)

**Steps**

1. Open: **Personal** `/todos`
    - listId: 2
1. **Add a todo** `doCreateTodo`
    - Todo Title: Dentist appointment
    - Due Date: 2026-01-20
    - Priority: high

**Checked at the end**: /todo `200`

| Item | Value | On the screen |
| --- | --- | --- |
| listId | 2 |  |
| title | Dentist appointment | Dentist appointment |
| note | null |  |
| dueDate | 2026-01-20 | 2026-01-20 |
| priority | high | high |
| done | false | open |
| completedAt | null |  |

<details open><summary>Screen Log (2)</summary>

<p align="center"><b>Personal</b> <code>TodoList</code></p>

<details open><summary>The words on the screen</summary>

```text
Todo (/lists)
My Lists (/lists)
Personal
All (/todos?listId=2) Open (/todos?listId=2&done=0) Done (/todos?listId=2&done=1)
Todo Title []
Note
Due Date []
Priority low * normal high
Add a todo
open Book the dentist (2) 2026-01-10 normal
Complete
open Go to the gym 2026-01-25 normal
Complete
open Review the insurance 2026-02-03 high
Complete
open Sort the photos 2026-02-07 high
Complete
open Call my parents normal
Complete
open Renew the license normal
Complete
open Renew the license (2) high
Complete
done Call my parents (2) 2026-01-19 normal
Reopen
done Book the dentist 2026-02-14 normal
Reopen
1 / 1
Clear completed todos
List Name [Personal]
Rename the list
Delete the list
```

</details>

<p align="center">↓ <b>Add a todo</b> <code>doCreateTodo</code></p>

<p align="center"><b>Dentist appointment</b> <code>Todo</code></p>

<details open><summary>The words on the screen</summary>

```text
Todo (/lists)
Todo List (/todos?listId=2)
Dentist appointment
Due Date
2026-01-20
Priority
high
Done Flag
open
Complete
Todo Title [Dentist appointment]
Note
Due Date [2026-01-20]
Priority low normal * high
Edit the todo
Delete the todo
```

</details>

</details>

**Story URI**

```text
app://self/todos?listId=2#link=self:doCreateTodo?title=Dentist+appointment&dueDate=2026-01-20&priority=high
```
