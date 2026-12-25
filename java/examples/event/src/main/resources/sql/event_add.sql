INSERT INTO events (id, title, starts_at, ends_at, place, description, capacity, taken, status, created_at)
VALUES (:eventId, :title, :startsAt, :endsAt, :place, :description, :capacity, 0, 'draft', :createdAt);
