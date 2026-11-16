-- Разовый бэкфилл замка профиля (ADR 0022). До появления отметки замка специалист уже
-- принимал ручные решения, но clients.profile_locked_at остался NULL. Ручное решение —
-- и одобрение, и отказ — означает, что человек посмотрел документы, поэтому такие профили
-- тоже должны быть заблокированы. Evidence живёт в заявках, а отметка — в clients, поэтому
-- миграция читает applications и обновляет clients; это разовый ремонт данных, а не
-- постоянная связь между схемами.
UPDATE clients.clients c
SET profile_locked_at = first_manual.decided_at
FROM (
  SELECT a.client_id, MIN(h.changed_at) AS decided_at
  FROM applications.credit_applications a
  JOIN applications.application_status_history h ON h.application_id = a.id
  WHERE h.event IN ('approve', 'reject')
  GROUP BY a.client_id
) first_manual
WHERE c.id = first_manual.client_id
  AND c.profile_locked_at IS NULL;
