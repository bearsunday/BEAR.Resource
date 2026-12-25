SELECT a.id, b.id, a.title FROM tasks a JOIN tasks b ON b.id = a.id + 1
