package lending.resource.app;

import bear.resource.Resource;
import bear.resource.ResourceUri;
import lending.domain.EquipmentCommand;
import lending.security.StaffOnly;

@ResourceUri("app://self/equipment-repair")
class EquipmentRepairResource {
    private final EquipmentCommand command;

    EquipmentRepairResource(EquipmentCommand command) {
        this.command = command;
    }

    @StaffOnly
    Resource<Void> onPut(String equipmentId) {
        return command.trouble(equipmentId, null) == 0
                ? Problems.equipmentNotFound(equipmentId)
                : Resource.seeOther("/equipment?equipmentId=" + equipmentId);
    }
}
