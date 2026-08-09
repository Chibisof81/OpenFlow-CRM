-- KPI менеджеров: конверсия и сумма сделок
SELECT
    manager,
    COUNT(*) AS total_deals,
    COUNT(*) FILTER (WHERE status = 'completed') AS completed_deals,
    COUNT(*) FILTER (WHERE status = 'approved') AS approved_deals,
    COUNT(*) FILTER (WHERE status = 'rejected') AS rejected_deals,
    COUNT(*) FILTER (WHERE status = 'cancelled') AS cancelled_deals,
    CASE
        WHEN COUNT(*) > 0 THEN ROUND(100.0 * COUNT(*) FILTER (WHERE status IN ('completed', 'approved')) / COUNT(*), 1)
        ELSE 0
    END AS conversion_percent,
    COALESCE(SUM(CAST(amount AS NUMERIC)) FILTER (WHERE status = 'completed'), 0) AS revenue
FROM public.deals
GROUP BY manager
ORDER BY revenue DESC
