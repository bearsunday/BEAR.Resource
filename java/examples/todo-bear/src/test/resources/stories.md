# ToDo (`todo`)

<!-- The stories.md of BEAR.Kata (ff66382), with the lines that begin with Flow, Story, Test and Note added. Story is a row of kata/stories.json and Test a JUnit test: together they are what checks the rule above them. -->

Split what you have to do into lists, give each todo a due date and a priority, and mark it done when it is finished.

- Actor: the user. One person uses it, and there is no login.
- ALPS: [alps.json](alps.json) / Kata: [kata.md](kata.md)

## User stories

- As a user, I want to split my todos into lists, so that work and personal todos do not get mixed.
  - Flow: flow-user-split-lists
  - Rule: Two lists cannot have the same name.
    - Story: User cannot create two lists with the same name
  - Rule: A list name is at most 50 characters.
- As a user, I want to write down a todo with a due date and a priority, so that I start it on time.
  - Flow: flow-user-write-todo
  - Rule: The title is required. The note and the due date are optional. The title and the note are at most 50 characters.
    - Test: todo.ApiStoryTest#aTitleThatIsTooLongIsRefused
    - Note: Nothing checks a missing title, or the length of a note.
  - Rule: The priority is one of low, normal and high, and it is normal if you do not choose one.
    - Story: User writes down a todo with a due date and a priority
    - Note: Nothing checks a priority that is not one of the three, or the one a todo gets when none is chosen.
  - Rule: The due date is a date without a time. A date in the past can be a due date.
    - Test: todo.ApiStoryTest#aBodyTheSchemaDoesNotAllowIsRefused
    - Note: Nothing checks a due date in the past.
  - Rule: A new todo starts as not done.
    - Story: User writes down a todo with a due date and a priority
- As a user, I want to see the todos that are not done first, so that I can pick what to do next right away.
  - Flow: flow-user-pick-next
  - Rule: Todos that are not done come before todos that are done.
    - Story: User sees the todos that are not done first, nearest due date first
    - Story: User marks a todo as done from the list
  - Rule: Within each side, todos are ordered by the nearest due date, and todos without a due date come last. The priority is not used for the order.
    - Story: User sees the todos that are not done first, nearest due date first
  - Rule: A page shows at most 20 todos, and the rest go to the next page.
    - Story: User sees the todos that are not done first, nearest due date first
    - Note: Nothing opens the second page.
- As a user, I want to change a todo later, so that I can follow a change of plan.
  - Flow: flow-user-edit-todo
  - Rule: A field you did not change stays as it was.
    - Story: User edits a todo and the fields left alone stay
  - Rule: The due date and the note can be removed by emptying them.
    - Story: User removes the due date of a todo
    - Note: Nothing empties a note.
- As a user, I want to mark a todo as done, so that I can see how far I have come.
  - Flow: flow-user-mark-done
  - Rule: Marking a todo keeps the date and time it was completed. Times are shown in Japan time (Asia/Tokyo), to the minute.
    - Story: User marks a finished todo as done
  - Rule: Marking a todo that is already marked does not change the completion time.
    - Story: User marks a todo that is already marked
- As a user, I want to unmark a todo I marked by mistake, so that my progress stays correct.
  - Flow: flow-user-unmark-done
  - Rule: Unmarking a todo also clears the completion time.
    - Story: User unmarks a todo marked by mistake
- As a user, I want to clear out todos I no longer need and todos that are done, so that the list stays short.
  - Flow: flow-user-clean-up
  - Rule: A todo can be deleted one at a time.
    - Story: User deletes a todo no longer needed
  - Rule: Clearing in bulk removes only the done todos of the open list. Other lists and todos that are not done stay.
    - Story: User clears the done todos in bulk
    - Test: todo.AbstractStoryTest#clearingTheDoneTodosLeavesTheOpenOnes
    - Note: Nothing checks that the other lists stay.
  - Rule: A deleted todo cannot be restored.
    - Story: User cannot open a deleted todo
- As a user, I want to rename a list, so that it fits how I split things now.
  - Flow: flow-user-rename-list
  - Rule: A list cannot be renamed to the name of another list. It can keep its current name.
    - Story: User cannot rename a list to the name of another list
    - Note: Nothing renames a list to the name it has.
- As a user, I want to delete a list I no longer need, so that the list of lists stays short.
  - Flow: flow-user-delete-list
  - Rule: Deleting a list deletes the todos in it too.
  - Rule: A deleted list cannot be restored.

## Out of scope

- Login, and keeping todos apart per user (one person uses it).
- Sharing lists or todos with other people.
- Reordering by hand (the order is decided by completion and due date).
- Repeating todos.
- Reminders when a due date comes near.
- Searching todos.
- Restoring what was deleted.
