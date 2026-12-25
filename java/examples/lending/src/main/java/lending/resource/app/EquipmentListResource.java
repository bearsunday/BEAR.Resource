package lending.resource.app;

import bear.resource.Default;
import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.LocalDate;
import java.util.List;
import lending.domain.Availability;
import lending.domain.Category;
import lending.domain.EquipmentQuery;
import lending.domain.Today;
import lending.security.SignedIn;
import org.jspecify.annotations.Nullable;

/** The equipment that fits the conditions. The body says the conditions, so that the links go on with them. */
@ResourceUri("app://self/equipments")
class EquipmentListResource {
    record EquipmentList(
            @Nullable String keyword,
            @Nullable Category category,
            @Nullable LocalDate startOn,
            @Nullable LocalDate endOn,
            boolean free,
            int page,
            int lastPage,
            int count,
            List<Item> equipments) {
    }

    record Item(String equipmentId, String name, Category category, Availability availability) {
    }

    private final EquipmentQuery equipments;
    private final Today today;

    EquipmentListResource(EquipmentQuery equipments, Today today) {
        this.equipments = equipments;
        this.today = today;
    }

    @SignedIn
    @Link(rel = "goEquipment", href = "app://self/equipment{?equipmentId,startOn,endOn}")
    @Link(rel = "goEquipmentList", href = "app://self/equipments{?keyword,category,startOn,endOn,free}")
    @Link(rel = "goMyLoanList", href = "app://self/loans")
    @Link(rel = "goDesk", href = "app://self/desk")
    @JsonSchema(value = "equipmentList.json", params = "equipment_search.json")
    Resource<EquipmentList> onGet(
            @Nullable String keyword,
            @Nullable Category category,
            @Nullable LocalDate startOn,
            @Nullable LocalDate endOn,
            @Default("false") boolean free,
            @Default("1") int page) {
        var day = today.get();
        var period = Period.asked(startOn, endOn, day);
        if (period.isBackwards()) {
            return Problems.backwards();
        }

        var words = keyword == null || keyword.isBlank() ? null : keyword.strip();
        var pages = equipments.search(words, category, period.from(day), period.to(day), free, day);
        var found = pages.page(page);

        return Resource.ok(new EquipmentList(
                words, category, period.startOn(), period.endOn(), free, found.number(), found.last(), pages.count(),
                found.items().stream().map(item -> new Item(item.equipmentId(), item.name(), item.category(), item.availability())).toList()));
    }
}
