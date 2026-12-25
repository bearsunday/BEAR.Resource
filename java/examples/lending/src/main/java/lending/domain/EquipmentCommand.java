package lending.domain;

import bear.mediaquery.DbQuery;
import org.jspecify.annotations.Nullable;

public interface EquipmentCommand {
    /** @param trouble null when it can be used again */
    @DbQuery("equipment_trouble")
    int trouble(String equipmentId, @Nullable String trouble);
}
