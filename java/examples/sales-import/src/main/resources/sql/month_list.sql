SELECT substr(sale_date, 1, 7) AS month, SUM(amount) AS month_total
FROM sales
GROUP BY substr(sale_date, 1, 7)
ORDER BY month DESC
