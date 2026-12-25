package lending.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import lending.domain.EquipmentQuery;
import lending.domain.LoanQuery;
import lending.domain.Today;
import lending.security.StaffOnly;
import org.jspecify.annotations.Nullable;

/** Who has a piece of equipment, and who comes next. */
@ResourceUri("app://self/equipment-loans")
class EquipmentLoanListResource {
    record EquipmentLoanList(String equipmentId, String equipmentName, @Nullable String trouble, List<LoanBody> loans) {
    }

    private final EquipmentQuery equipments;
    private final LoanQuery loans;
    private final Today today;

    EquipmentLoanListResource(EquipmentQuery equipments, LoanQuery loans, Today today) {
        this.equipments = equipments;
        this.loans = loans;
        this.today = today;
    }

    @StaffOnly
    @Link(rel = "goLoan", href = "app://self/loan{?loanId}")
    @Link(rel = "goEquipment", href = "app://self/equipment{?equipmentId}")
    @Link(rel = "goDesk", href = "app://self/desk")
    @JsonSchema("equipmentLoanList.json")
    Resource<EquipmentLoanList> onGet(String equipmentId) {
        var day = today.get();

        return equipments.item(equipmentId)
                .map(equipment -> Resource.ok(new EquipmentLoanList(
                        equipmentId, equipment.name(), equipment.trouble(), LoanBody.of(loans.ofEquipment(equipmentId, day), day))))
                .orElseGet(() -> Problems.equipmentNotFound(equipmentId));
    }
}
