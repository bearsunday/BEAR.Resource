package sales.resource.app;

import bear.resource.Default;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import sales.domain.MonthQuery;
import sales.domain.MonthTotal;

@ResourceUri("app://self/months")
class MonthListResource {
    record MonthListBody(int page, int lastPage, List<MonthTotal> months) {
    }

    private final MonthQuery months;

    MonthListResource(MonthQuery months) {
        this.months = months;
    }

    @Link(rel = "goMonth", href = "app://self/month{?month}")
    @Link(rel = "goMonthList", href = "app://self/months")
    @Link(rel = "goImportList", href = "app://self/imports")
    @JsonSchema("monthList.json")
    Resource<MonthListBody> onGet(@Default("1") int page) {
        var found = months.list().page(page);

        return Resource.ok(new MonthListBody(found.number(), found.last(), found.items()));
    }
}
