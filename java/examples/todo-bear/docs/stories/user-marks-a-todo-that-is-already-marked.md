---
title: "User marks a todo that is already marked"
generator: bear-story-docs
---

[Story Docs](index.md) · [Rules](rules.md)

# User marks a todo that is already marked

Marking a done todo as done again changes nothing. The completion time stays the first one.

**Rules it checks**

- [Marking a todo that is already marked does not change the completion time.](rules.md#marking-a-todo-that-is-already-marked-does-not-change-the-completion-time)

**Steps**

1. Open: `/todo`
    - todoId: 0a85731b-741b-466b-8e2b-6553bf1da7bd
1. `doCompleteTodo` Complete

**Checked at the end**: /todo `200`

| Item | Value |
| --- | --- |
| done | true |
| completedAt | 2026-01-04T03:33:08Z |

> No screen: the row is `apiOnly`, one that follows a link the pages do not offer. It was checked on the API, whose log is below.

**Story URI**

```text
app://self/todo?todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd#link=self:doCompleteTodo
```

<details><summary>HTTP Log (API)</summary>

```text
curl -s -i -H 'Accept: application/hal+json' 'http://localhost:8080/todo?todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd'

HTTP/1.1 200
content-type: application/hal+json
transfer-encoding: chunked

{
  "todoId" : "0a85731b-741b-466b-8e2b-6553bf1da7bd",
  "listId" : 1,
  "title" : "Book a meeting room (2)",
  "note" : "Do it in the morning",
  "dueDate" : "2026-01-11",
  "priority" : "normal",
  "completedAt" : "2026-01-04T03:33:08Z",
  "done" : true,
  "_links" : {
    "self" : {
      "href" : "/todo?todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd"
    },
    "goTodoList" : {
      "href" : "/todos?listId=1"
    },
    "doUpdateTodo" : {
      "href" : "/todo?todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd",
      "method" : "put"
    },
    "doCompleteTodo" : {
      "href" : "/todo-complete?todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd",
      "method" : "put"
    },
    "doReopenTodo" : {
      "href" : "/todo-reopen?todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd",
      "method" : "put"
    },
    "doDeleteTodo" : {
      "href" : "/todo?todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd",
      "method" : "delete"
    }
  }
}

curl -s -i -H 'Accept: application/hal+json' -X 'PUT' --data-urlencode 'todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd' 'http://localhost:8080/todo-complete'

HTTP/1.1 303
content-length: 0
content-type: application/hal+json
location: /todo?todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd



curl -s -i -H 'Accept: application/hal+json' 'http://localhost:8080/todo?todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd'

HTTP/1.1 200
content-type: application/hal+json
transfer-encoding: chunked

{
  "todoId" : "0a85731b-741b-466b-8e2b-6553bf1da7bd",
  "listId" : 1,
  "title" : "Book a meeting room (2)",
  "note" : "Do it in the morning",
  "dueDate" : "2026-01-11",
  "priority" : "normal",
  "completedAt" : "2026-01-04T03:33:08Z",
  "done" : true,
  "_links" : {
    "self" : {
      "href" : "/todo?todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd"
    },
    "goTodoList" : {
      "href" : "/todos?listId=1"
    },
    "doUpdateTodo" : {
      "href" : "/todo?todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd",
      "method" : "put"
    },
    "doCompleteTodo" : {
      "href" : "/todo-complete?todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd",
      "method" : "put"
    },
    "doReopenTodo" : {
      "href" : "/todo-reopen?todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd",
      "method" : "put"
    },
    "doDeleteTodo" : {
      "href" : "/todo?todoId=0a85731b-741b-466b-8e2b-6553bf1da7bd",
      "method" : "delete"
    }
  }
}
```

</details>
