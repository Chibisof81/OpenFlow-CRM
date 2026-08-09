-- Активные задачи на согласование
SELECT
    wt.id AS task_id,
    wt.workflow_id,
    wt.task_name,
    wt.assignee,
    wt.status,
    wt.date_created,
    wt.date_updated,
    d.name AS deal_name,
    d.amount AS deal_amount
FROM public.workflow_tasks wt
LEFT JOIN public.deals d ON d.id = CAST(wt.context->>'deal_id' AS UUID)
WHERE wt.status = 'pending'
ORDER BY wt.date_created ASC
