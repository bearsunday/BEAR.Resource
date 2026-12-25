package lending.domain;

import bear.mediaquery.DbQuery;
import bear.mediaquery.Pager;
import bear.mediaquery.Pages;
import java.time.LocalDate;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface EquipmentQuery {
    @DbQuery("equipment_item")
    Optional<Equipment> item(String equipmentId);

    /** By name. A null condition is none. */
    @DbQuery("equipment_search")
    @Pager(8)
    Pages<FoundEquipment> search(
            @Nullable String keyword, @Nullable Category category, LocalDate startOn, LocalDate endOn, boolean free, LocalDate today);
}
