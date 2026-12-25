---
title: "Story Docs"
generator: bear-story-docs
---

# Story Docs

**[Rules](rules.md)** (20)

- With a story: 15
- [With a test alone](rules.md#tested): 2
- [**With nothing**](rules.md#unchecked): 3

**Stories** (17)

- Passed: 17
- Failed: 0
- Not run: 0
- Without a screen, checked on the API: 1
- [**Under no rule**](rules.md#unruled): 4

**Transitions** (12)

- [**Not followed**](#unfollowed): 0
- [**Not as the design says**](#differences): 1

| Story | Flow |
| --- | --- |
| **As a user, I want to split my todos into lists, so that work and personal todos do not get mixed.** | |
| [User splits todos into lists](user-splits-todos-into-lists.md) | /lists<br>/todos (1)<br>/lists `200` |
| [User cannot create two lists with the same name](user-cannot-create-two-lists-with-the-same-name.md) | /lists<br>/lists `409` |
| **As a user, I want to write down a todo with a due date and a priority, so that I start it on time.** | |
| [User writes down a todo with a due date and a priority](user-writes-down-a-todo-with-a-due-date-and-a-priority.md) | /todos<br>/todo `200` |
| **As a user, I want to see the todos that are not done first, so that I can pick what to do next right away.** | |
| [User sees the todos that are not done first, nearest due date first](user-sees-the-todos-that-are-not-done-first-nearest-due-date-first.md) | /lists<br>/todos `200` |
| [User picks the next todo](user-picks-the-next-todo.md) | /lists<br>/todos (1)<br>/todo `200` |
| **As a user, I want to change a todo later, so that I can follow a change of plan.** | |
| [User edits a todo and the fields left alone stay](user-edits-a-todo-and-the-fields-left-alone-stay.md) | /todos<br>/todo `200` |
| [User removes the due date of a todo](user-removes-the-due-date-of-a-todo.md) | /todos<br>/todo `200` |
| **As a user, I want to mark a todo as done, so that I can see how far I have come.** | |
| [User marks a finished todo as done](user-marks-a-finished-todo-as-done.md) | /todos<br>/todo (2)<br>/todo `200` |
| [User marks a todo as done from the list](user-marks-a-todo-as-done-from-the-list.md) | /todos<br>/todo-complete (2)<br>/todos `200` |
| [User marks a todo that is already marked](user-marks-a-todo-that-is-already-marked.md) | /todo<br>/todo-complete (1)<br>/todo `200` |
| **As a user, I want to unmark a todo I marked by mistake, so that my progress stays correct.** | |
| [User unmarks a todo marked by mistake](user-unmarks-a-todo-marked-by-mistake.md) | /todos<br>/todo (4)<br>/todo `200` |
| **As a user, I want to clear out todos I no longer need and todos that are done, so that the list stays short.** | |
| [User deletes a todo no longer needed](user-deletes-a-todo-no-longer-needed.md) | /todos<br>/todo (1)<br>/todos `200` |
| [User cannot open a deleted todo](user-cannot-open-a-deleted-todo.md) | /todos<br>/todo (2)<br>/todo `404` |
| [User clears the done todos in bulk](user-clears-the-done-todos-in-bulk.md) | /todos<br>/todo-clear (1)<br>/todos `200` |
| **As a user, I want to rename a list, so that it fits how I split things now.** | |
| [User renames a list](user-renames-a-list.md) | /todos<br>/list-rename (1)<br>/todos `200` |
| [User cannot rename a list to the name of another list](user-cannot-rename-a-list-to-the-name-of-another-list.md) | /todos<br>/list-rename `409` |
| **As a user, I want to delete a list I no longer need, so that the list of lists stays short.** | |
| [User deletes a list no longer needed](user-deletes-a-list-no-longer-needed.md) | /todos<br>/lists `200` |

<a id="unfollowed"></a>

## Unfollowed Transitions (0)


<a id="differences"></a>

## Not as the Design Says (1)

- goTodoList takes done, and the @Link of app://self/todo does not say it<br>Meant: Back to the whole list, whether this one is done or not
