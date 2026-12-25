package orders.domain;

import bear.mediaquery.DbQuery;

/** The stock an order needs, all its lines at once. */
public interface StockCommand {
    /** Changes nothing and answers 0 when one of the lines is short. */
    @DbQuery("stock_take")
    int take(String orderId);

    @DbQuery("stock_return")
    void giveBack(String orderId);
}
