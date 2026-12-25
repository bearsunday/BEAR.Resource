---
title: "Rules"
generator: bear-story-docs
---

[Story Docs](index.md)

# Rules

<a id="unchecked"></a>

**Rules nothing checks** (3)

- [A list name is at most 50 characters.](#a-list-name-is-at-most-50-characters)
- [Deleting a list deletes the todos in it too.](#deleting-a-list-deletes-the-todos-in-it-too)
- [A deleted list cannot be restored.](#a-deleted-list-cannot-be-restored)

<a id="tested"></a>

**Rules checked by a test alone, which has no screen to read** (2)

- [The title is required. The note and the due date are optional. The title and the note are at most 50 characters.](#the-title-is-required-the-note-and-the-due-date-are-optional-the-title-and-the-note-are-at-most-50-characters)
- [The due date is a date without a time. A date in the past can be a due date.](#the-due-date-is-a-date-without-a-time-a-date-in-the-past-can-be-a-due-date)

<a id="unruled"></a>

**Stories under no rule** (4)

- [User splits todos into lists](user-splits-todos-into-lists.md)
- [User picks the next todo](user-picks-the-next-todo.md)
- [User renames a list](user-renames-a-list.md)
- [User deletes a list no longer needed](user-deletes-a-list-no-longer-needed.md)

## As a user, I want to split my todos into lists, so that work and personal todos do not get mixed.

<a id="two-lists-cannot-have-the-same-name"></a>

### Two lists cannot have the same name.

| Story | Where it ends |
| --- | --- |
| [User cannot create two lists with the same name](user-cannot-create-two-lists-with-the-same-name.md)<br>Creating a list with the existing name "Work" is refused with 409. | `409` List name is already used |


<a id="a-list-name-is-at-most-50-characters"></a>

### A list name is at most 50 characters.

> **No story and no test checks this rule.**


### Stories under no rule

| Story | Where it ends |
| --- | --- |
| [User splits todos into lists](user-splits-todos-into-lists.md)<br>The user creates a new list "Study" from the list of lists and goes back to the list of lists. The new list comes last with 0 open todos. | `200` lists.8.listName: Study<br>lists.8.openCount: 0 |


## As a user, I want to write down a todo with a due date and a priority, so that I start it on time.

<a id="the-title-is-required-the-note-and-the-due-date-are-optional-the-title-and-the-note-are-at-most-50-characters"></a>

### The title is required. The note and the due date are optional. The title and the note are at most 50 characters.

- Test: `todo.ApiStoryTest#aTitleThatIsTooLongIsRefused`
- Note: Nothing checks a missing title, or the length of a note.

<a id="the-priority-is-one-of-low-normal-and-high-and-it-is-normal-if-you-do-not-choose-one"></a>

### The priority is one of low, normal and high, and it is normal if you do not choose one.

| Story | Where it ends |
| --- | --- |
| [User writes down a todo with a due date and a priority](user-writes-down-a-todo-with-a-due-date-and-a-priority.md)<br>The user adds a todo with a due date and a priority to the list "Personal". The new todo is not done and shows the due date and the priority. | `200` listId: 2<br>title: Dentist appointment<br>note: null<br>dueDate: 2026-01-20<br>priority: high<br>done: false<br>completedAt: null |

- Note: Nothing checks a priority that is not one of the three, or the one a todo gets when none is chosen.

<a id="the-due-date-is-a-date-without-a-time-a-date-in-the-past-can-be-a-due-date"></a>

### The due date is a date without a time. A date in the past can be a due date.

- Test: `todo.ApiStoryTest#aBodyTheSchemaDoesNotAllowIsRefused`
- Note: Nothing checks a due date in the past.

<a id="a-new-todo-starts-as-not-done"></a>

### A new todo starts as not done.

| Story | Where it ends |
| --- | --- |
| [User writes down a todo with a due date and a priority](user-writes-down-a-todo-with-a-due-date-and-a-priority.md)<br>The user adds a todo with a due date and a priority to the list "Personal". The new todo is not done and shows the due date and the priority. | `200` listId: 2<br>title: Dentist appointment<br>note: null<br>dueDate: 2026-01-20<br>priority: high<br>done: false<br>completedAt: null |


## As a user, I want to see the todos that are not done first, so that I can pick what to do next right away.

<a id="todos-that-are-not-done-come-before-todos-that-are-done"></a>

### Todos that are not done come before todos that are done.

| Story | Where it ends |
| --- | --- |
| [User sees the todos that are not done first, nearest due date first](user-sees-the-todos-that-are-not-done-first-nearest-due-date-first.md)<br>The user opens the list "Work" from the list of lists. Open todos come in order of the nearest due date, those without a due date follow, and done todos come last. | `200` listName: Work<br>page: 1<br>lastPage: 2<br>todos.0.done: false<br>todos.0.dueDate: 2026-01-05<br>todos.12.done: false<br>todos.12.dueDate: 2026-02-08<br>todos.13.done: false<br>todos.13.dueDate: null<br>todos.17.done: false<br>todos.18.done: true<br>todos.18.dueDate: 2026-01-11 |
| [User marks a todo as done from the list](user-marks-a-todo-as-done-from-the-list.md)<br>The user marks a todo as done from the list. It moves behind the open todos, to the front of the done todos. | `200` todos.16.done: false<br>todos.17.todoId: d447aebc-2c14-4666-9879-41d2f4d6914a<br>todos.17.done: true |


<a id="within-each-side-todos-are-ordered-by-the-nearest-due-date-and-todos-without-a-due-date-come-last-the-priority-is-not-used-for-the-order"></a>

### Within each side, todos are ordered by the nearest due date, and todos without a due date come last. The priority is not used for the order.

| Story | Where it ends |
| --- | --- |
| [User sees the todos that are not done first, nearest due date first](user-sees-the-todos-that-are-not-done-first-nearest-due-date-first.md)<br>The user opens the list "Work" from the list of lists. Open todos come in order of the nearest due date, those without a due date follow, and done todos come last. | `200` listName: Work<br>page: 1<br>lastPage: 2<br>todos.0.done: false<br>todos.0.dueDate: 2026-01-05<br>todos.12.done: false<br>todos.12.dueDate: 2026-02-08<br>todos.13.done: false<br>todos.13.dueDate: null<br>todos.17.done: false<br>todos.18.done: true<br>todos.18.dueDate: 2026-01-11 |


<a id="a-page-shows-at-most-20-todos-and-the-rest-go-to-the-next-page"></a>

### A page shows at most 20 todos, and the rest go to the next page.

| Story | Where it ends |
| --- | --- |
| [User sees the todos that are not done first, nearest due date first](user-sees-the-todos-that-are-not-done-first-nearest-due-date-first.md)<br>The user opens the list "Work" from the list of lists. Open todos come in order of the nearest due date, those without a due date follow, and done todos come last. | `200` listName: Work<br>page: 1<br>lastPage: 2<br>todos.0.done: false<br>todos.0.dueDate: 2026-01-05<br>todos.12.done: false<br>todos.12.dueDate: 2026-02-08<br>todos.13.done: false<br>todos.13.dueDate: null<br>todos.17.done: false<br>todos.18.done: true<br>todos.18.dueDate: 2026-01-11 |

- Note: Nothing opens the second page.

### Stories under no rule

| Story | Where it ends |
| --- | --- |
| [User picks the next todo](user-picks-the-next-todo.md)<br>The user looks at only the open todos of the list "Work" and opens the one with the nearest due date. | `200` title: Send the estimate<br>dueDate: 2026-01-05<br>done: false |


## As a user, I want to change a todo later, so that I can follow a change of plan.

<a id="a-field-you-did-not-change-stays-as-it-was"></a>

### A field you did not change stays as it was.

| Story | Where it ends |
| --- | --- |
| [User edits a todo and the fields left alone stay](user-edits-a-todo-and-the-fields-left-alone-stay.md)<br>The user changes the title and the priority of a todo. The note and the due date that were not sent keep their previous values. | `200` title: Resend the estimate<br>priority: high<br>note: Do it in the morning<br>dueDate: 2026-01-05<br>done: false |


<a id="the-due-date-and-the-note-can-be-removed-by-emptying-them"></a>

### The due date and the note can be removed by emptying them.

| Story | Where it ends |
| --- | --- |
| [User removes the due date of a todo](user-removes-the-due-date-of-a-todo.md)<br>The user sends an empty due date to remove it. The title and the priority keep their previous values. | `200` title: Send the estimate<br>dueDate: null<br>priority: normal |

- Note: Nothing empties a note.

## As a user, I want to mark a todo as done, so that I can see how far I have come.

<a id="marking-a-todo-keeps-the-date-and-time-it-was-completed-times-are-shown-in-japan-time-asia-tokyo-to-the-minute"></a>

### Marking a todo keeps the date and time it was completed. Times are shown in Japan time (Asia/Tokyo), to the minute.

| Story | Where it ends |
| --- | --- |
| [User marks a finished todo as done](user-marks-a-finished-todo-as-done.md)<br>The user marks a finished todo as done. The todo shows the completion time. | `200` done: true<br>completedAt: 2026-01-15T09:00:00Z |


<a id="marking-a-todo-that-is-already-marked-does-not-change-the-completion-time"></a>

### Marking a todo that is already marked does not change the completion time.

| Story | Where it ends |
| --- | --- |
| [User marks a todo that is already marked](user-marks-a-todo-that-is-already-marked.md)<br>Marking a done todo as done again changes nothing. The completion time stays the first one. | `200` done: true<br>completedAt: 2026-01-04T03:33:08Z |


## As a user, I want to unmark a todo I marked by mistake, so that my progress stays correct.

<a id="unmarking-a-todo-also-clears-the-completion-time"></a>

### Unmarking a todo also clears the completion time.

| Story | Where it ends |
| --- | --- |
| [User unmarks a todo marked by mistake](user-unmarks-a-todo-marked-by-mistake.md)<br>The user unmarks a todo marked as done by mistake. The mark and the completion time are gone. | `200` done: false<br>completedAt: null |


## As a user, I want to clear out todos I no longer need and todos that are done, so that the list stays short.

<a id="a-todo-can-be-deleted-one-at-a-time"></a>

### A todo can be deleted one at a time.

| Story | Where it ends |
| --- | --- |
| [User deletes a todo no longer needed](user-deletes-a-todo-no-longer-needed.md)<br>The user opens a todo no longer needed, deletes it and goes back to the list. The deleted todo is gone and the next todo comes first. | `200` todos.0.todoId: d557f480-07eb-4a87-a5d7-bc3e148a55f2<br>todos.0.title: Prepare for the interview |


<a id="clearing-in-bulk-removes-only-the-done-todos-of-the-open-list-other-lists-and-todos-that-are-not-done-stay"></a>

### Clearing in bulk removes only the done todos of the open list. Other lists and todos that are not done stay.

| Story | Where it ends |
| --- | --- |
| [User clears the done todos in bulk](user-clears-the-done-todos-in-bulk.md)<br>The user deletes the done todos of the list "Work" in bulk. Looking at only the done todos shows none. | `200` listName: Work<br>todos: \[\] |

- Test: `todo.AbstractStoryTest#clearingTheDoneTodosLeavesTheOpenOnes`
- Note: Nothing checks that the other lists stay.

<a id="a-deleted-todo-cannot-be-restored"></a>

### A deleted todo cannot be restored.

| Story | Where it ends |
| --- | --- |
| [User cannot open a deleted todo](user-cannot-open-a-deleted-todo.md)<br>Opening a deleted todo again gives 404. | `404` Todo not found |


## As a user, I want to rename a list, so that it fits how I split things now.

<a id="a-list-cannot-be-renamed-to-the-name-of-another-list-it-can-keep-its-current-name"></a>

### A list cannot be renamed to the name of another list. It can keep its current name.

| Story | Where it ends |
| --- | --- |
| [User cannot rename a list to the name of another list](user-cannot-rename-a-list-to-the-name-of-another-list.md)<br>Renaming to the existing name "Work" is refused with 409. | `409` List name is already used |

- Note: Nothing renames a list to the name it has.

### Stories under no rule

| Story | Where it ends |
| --- | --- |
| [User renames a list](user-renames-a-list.md)<br>The user renames the list "Someday" to "Later". | `200` listId: 7<br>listName: Later |


## As a user, I want to delete a list I no longer need, so that the list of lists stays short.

<a id="deleting-a-list-deletes-the-todos-in-it-too"></a>

### Deleting a list deletes the todos in it too.

> **No story and no test checks this rule.**


<a id="a-deleted-list-cannot-be-restored"></a>

### A deleted list cannot be restored.

> **No story and no test checks this rule.**


### Stories under no rule

| Story | Where it ends |
| --- | --- |
| [User deletes a list no longer needed](user-deletes-a-list-no-longer-needed.md)<br>The user deletes the list "Moving" and goes back to the list of lists. "Moving" is no longer listed. | `200` lists.4.listName: Trip prep<br>lists.5.listName: Someday |
