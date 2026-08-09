-- Топ клиентов по сумме сделок
SELECT
    c.name AS client_name,
    COUNT(d.id) AS deal_count,
    COALESCE(SUM(CAST(d.amount AS NUMERIC)), 0) AS total_amount,
    COALESCE(SUM(CAST(d.amount AS NUMERIC)) FILTER (WHERE d.status = 'completed'), 0) AS revenue
FROM public.clients c
LEFT JOIN public.deals d ON d.client = c.id
GROUP BY c.id, c.name
ORDER BY total_amount DESC
LIMIT 20
