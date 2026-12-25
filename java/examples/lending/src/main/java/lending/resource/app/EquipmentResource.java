package lending.resource.app;

import static bear.resource.Method.POST;
import static bear.resource.Method.PUT;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.time.LocalDate;
import java.util.List;
import lending.domain.Availability;
import lending.domain.Category;
import lending.domain.EquipmentQuery;
import lending.domain.LoanQuery;
import lending.domain.LoanState;
import lending.domain.Today;
import lending.security.SignedIn;
import org.jspecify.annotations.Nullable;

@ResourceUri("app://self/equipment")
class EquipmentResource {
    /** @param startOn of the period that was asked for, which {@code doReserve} goes on with */
    record EquipmentBody(
            String equipmentId,
            String name,
            Category category,
            String note,
            int maxDays,
            @Nullable String trouble,
            @Nullable LocalDate startOn,
            @Nullable LocalDate endOn,
            Availability availability,
            List<Taken> taken) {
    }

    record Taken(LocalDate startOn, LocalDate endOn, boolean overdue) {
    }

    private final EquipmentQuery equipments;
    private final LoanQuery loans;
    private final Today today;

    EquipmentResource(EquipmentQuery equipments, LoanQuery loans, Today today) {
        this.equipments = equipments;
        this.loans = loans;
        this.today = today;
    }

    @SignedIn
    @Link(rel = "doReserve", href = "app://self/loans{?equipmentId,startOn,endOn}", method = POST)
    @Link(rel = "goEquipment", href = "app://self/equipment{?equipmentId}")
    @Link(rel = "goEquipmentList", href = "app://self/equipments{?startOn,endOn}")
    @Link(rel = "goMyLoanList", href = "app://self/loans")
    @Link(rel = "goEquipmentLoanList", href = "app://self/equipment-loans{?equipmentId}")
    @Link(rel = "doReportTrouble", href = "app://self/equipment-trouble{?equipmentId}", method = PUT)
    @Link(rel = "doRepairEquipment", href = "app://self/equipment-repair{?equipmentId}", method = PUT)
    @JsonSchema("equipment.json")
    Resource<EquipmentBody> onGet(String equipmentId, @Nullable LocalDate startOn, @Nullable LocalDate endOn) {
        var day = today.get();
        var period = Period.asked(startOn, endOn, day);
        if (period.isBackwards()) {
            return Problems.backwards();
        }

        return equipments.item(equipmentId).map(equipment -> {
            var open = loans.ofEquipment(equipmentId, day);
            var taken = open.stream().anyMatch(loan -> loan.takes(period.from(day), period.to(day), day));

            return Resource.ok(new EquipmentBody(
                    equipmentId, equipment.name(), equipment.category(), equipment.note(), equipment.maxDays(), equipment.trouble(),
                    period.startOn(), period.endOn(), Availability.of(equipment.trouble(), taken),
                    open.stream()
                            .map(loan -> new Taken(loan.startOn(), loan.takenUntil(day), loan.state(day) == LoanState.OVERDUE))
                            .toList()));
        }).orElseGet(() -> Problems.equipmentNotFound(equipmentId));
    }
}
