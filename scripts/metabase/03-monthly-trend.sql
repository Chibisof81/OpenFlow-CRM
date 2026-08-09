-- Динамика сделок по месяцам
SELECT
    DATE_TRUNC('month', date_created) AS month,
    status,
    COUNT(*) AS deal_count,
    COALESCE(SUM(CAST(amount AS NUMERIC)), 0) AS total_amount
FROM public.deals
GROUP BY month, status
ORDER BY month DESC, status
