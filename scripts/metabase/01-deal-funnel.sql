-- Воронка продаж: количество сделок по статусам
SELECT
    status,
    COUNT(*) AS deal_count,
    COALESCE(SUM(CAST(amount AS NUMERIC)), 0) AS total_amount
FROM public.deals
GROUP BY status
ORDER BY
    CASE status
        WHEN 'draft' THEN 1
        WHEN 'needs_approval' THEN 2
        WHEN 'approved' THEN 3
        WHEN 'rejected' THEN 4
        WHEN 'completed' THEN 5
        WHEN 'cancelled' THEN 6
        ELSE 7
    END
