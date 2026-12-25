package sales.domain;

import bear.mediaquery.DbQuery;
import bear.mediaquery.Pager;
import bear.mediaquery.Pages;
import java.util.List;

public interface MonthQuery {
    /** The months with sales, the latest first. */
    @DbQuery("month_list")
    @Pager(20)
    Pages<MonthTotal> list();

    /** The products of the month, the largest amount first; empty when the month has no sales. */
    @DbQuery("month_item")
    List<ProductSales> item(String month);
}
