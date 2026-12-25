package lending.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import lending.domain.EquipmentCommand;
import lending.security.StaffOnly;

@ResourceUri("app://self/equipment-trouble")
class EquipmentTroubleResource {
    private final EquipmentCommand command;

    EquipmentTroubleResource(EquipmentCommand command) {
        this.command = command;
    }

    /** The reservations stay, and the answer is whom to call. */
    @StaffOnly
    @JsonSchema(params = "equipment_trouble.json")
    Resource<Void> onPut(String equipmentId, String trouble) {
        return command.trouble(equipmentId, trouble.strip()) == 0
                ? Problems.equipmentNotFound(equipmentId)
                : Resource.seeOther("/equipment-loans?equipmentId=" + equipmentId);
    }
}
