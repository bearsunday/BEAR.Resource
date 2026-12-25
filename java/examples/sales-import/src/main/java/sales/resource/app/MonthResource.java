package sales.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import sales.domain.MonthQuery;
import sales.domain.ProductSales;

@ResourceUri("app://self/month")
class MonthResource {
    record MonthBody(String month, long monthTotal, List<ProductSales> products) {
    }

    private final MonthQuery months;

    MonthResource(MonthQuery months) {
        this.months = months;
    }

    @Link(rel = "goMonthList", href = "app://self/months")
    @JsonSchema(value = "month.json", params = "month.json")
    Resource<MonthBody> onGet(String month) {
        var products = months.item(month);
        if (products.isEmpty()) {
            return Problems.monthNotFound(month);
        }

        return Resource.ok(new MonthBody(month, products.stream().mapToLong(ProductSales::amount).sum(), products));
    }
}
