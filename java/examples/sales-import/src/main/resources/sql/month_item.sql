SELECT product_name, SUM(quantity) AS quantity, SUM(amount) AS amount
FROM sales
WHERE sale_date >= :month || '-01' AND sale_date < date(:month || '-01', '+1 month')
GROUP BY product_name
ORDER BY amount DESC, product_name;
