package bear.resource.story;

import static bear.resource.Method.POST;
import static bear.resource.Method.PUT;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceRegistry;
import bear.resource.ResourceUri;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** A clinic of two doctors, whole and with the second doctor forgotten in one place or another. */
class AlpsContractTest {
    record SlotList(int doctorId, LocalDate date) {
    }

    @ResourceUri("app://self/slots")
    static class Slots {
        @Link(rel = "goSlotList", href = "app://self/slots{?doctorId,date}")
        @Link(rel = "doBook", href = "app://self/bookings{?doctorId,date,time,symptoms}", method = POST)
        @JsonSchema("slotList.json")
        Resource<SlotList> onGet(@Nullable Integer doctorId, @Nullable LocalDate date) {
            return Resource.empty();
        }
    }

    record Written(int doctorId, LocalDate date, String time, String symptoms) {
    }

    @ResourceUri("app://self/bookings")
    static class Bookings {
        @Link(rel = "goBooking", href = "app://self/booking?token={applicationToken}")
        Resource<Void> onPost(Written written) {
            return Resource.empty();
        }
    }

    record BookingBody(String bookingId, @JsonProperty("symptoms") String whatHurts) {
    }

    @ResourceUri("app://self/booking")
    static class Booking {
        @Link(rel = "doCancel", href = "app://self/cancel{?bookingId}", method = PUT)
        Resource<BookingBody> onGet(String token) {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/cancel")
    static class Cancel {
        Resource<Void> onPut(String bookingId) {
            return Resource.empty();
        }
    }

    @Test
    void anApplicationThatIsWhatItsDesignSays() {
        assertThatCode(() -> contract(new Slots(), new Bookings(), new Booking(), new Cancel()).verify()).doesNotThrowAnyException();
    }

    @ResourceUri("app://self/bookings")
    static class BookingsOfOneDoctor {
        @Link(rel = "goBooking", href = "app://self/booking?token={applicationToken}")
        Resource<Void> onPost(LocalDate date, String time, String symptoms, @Nullable String phone) {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/slots")
    static class SlotsOfOneDoctor {
        @Link(rel = "goSlotList", href = "app://self/slots{?date}")
        @Link(rel = "doBook", href = "app://self/bookings{?date,time}", method = POST)
        @JsonSchema("oldSlotList.json")
        Resource<SlotList> onGet(@Nullable Integer doctorId, @Nullable LocalDate date) {
            return Resource.empty();
        }
    }

    @Test
    void whatTakesTheOldNamesIsToldWithBothPlaces() {
        assertThatThrownBy(() -> contract(new SlotsOfOneDoctor(), new BookingsOfOneDoctor(), new Booking(), new Cancel()).verify())
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("""
                        doBook takes doctorId, and POST app://self/bookings does not
                              design: contract/alps.json:22
                              code:   bear.resource.story.AlpsContractTest$BookingsOfOneDoctor.onPost
                        """)
                .hasMessageContaining("POST app://self/bookings takes phone, and doBook does not\n      design: contract/alps.json:21\n")
                .hasMessageContaining("SlotList has doctorId, and oldSlotList.json does not\n      design: contract/alps.json:4\n      code:   contract/json_schema/oldSlotList.json\n")
                .hasMessageContaining("SlotList has time, and oldSlotList.json does not\n")
                .hasMessageContaining("oldSlotList.json has clock, and SlotList does not\n");
    }

    @ResourceUri("app://self/slots")
    static class SlotsWhoseLinksForget {
        @Link(rel = "goSlotList", href = "app://self/slots{?date}")
        @Link(rel = "doBook", href = "app://self/bookings{?date}", method = POST)
        @JsonSchema("slotList.json")
        Resource<SlotList> onGet(@Nullable Integer doctorId, @Nullable LocalDate date) {
            return Resource.empty();
        }
    }

    /** The state has the doctor. The time is that of a row, and the symptoms are for the form to ask. */
    @Test
    void aLinkPassesOnWhatTheStateHas() {
        assertThatThrownBy(() -> contract(new SlotsWhoseLinksForget(), new Bookings(), new Booking(), new Cancel()).verify())
                .hasMessageContaining("goSlotList takes doctorId, and the @Link of app://self/slots does not say it\n      design: contract/alps.json:17\n")
                .hasMessageContaining("doBook takes doctorId, and the @Link of app://self/slots does not say it\n")
                .hasMessageNotContaining("time").hasMessageNotContaining("symptoms");
    }

    @ResourceUri("app://self/cancel")
    static class CancelThatLeadsElsewhere {
        @Link(rel = "goSlotList", href = "app://self/booking")
        Resource<Void> onPut(String bookingId) {
            return Resource.empty();
        }
    }

    @Test
    void aStateIsOneResourceAndALinkToItSaysWhatItRequires() {
        assertThatThrownBy(() -> contract(new Slots(), new Bookings(), new Booking(), new CancelThatLeadsElsewhere()).verify())
                .hasMessageContaining("goSlotList leads to app://self/slots, and SlotList is app://self/booking\n");
    }

    record OldBooking(String bookingId, String phone) {
    }

    @ResourceUri("app://self/booking")
    static class BookingWithoutItsLink {
        @Link(rel = "doDelete", href = "app://self/cancel{?bookingId}", method = PUT)
        Resource<OldBooking> onGet(String token) {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/report")
    static class Report {
        Resource<OldBooking> onGet() {
            return Resource.empty();
        }
    }

    @Test
    void statesAndTransitionsThatAreOnOneSideOnly() {
        assertThatThrownBy(() -> contract(new Slots(), new Bookings(), new BookingWithoutItsLink(), new Cancel(), new Report()).verify())
                .hasMessageContaining("Booking has doCancel, and app://self/booking does not\n")
                .hasMessageContaining("app://self/booking has doDelete, and the design does not\n")
                .hasMessageContaining("app://self/report answers GET, and is no state\n")
                .hasMessageContaining("Booking has symptoms, and bear.resource.story.AlpsContractTest$OldBooking does not\n")
                .hasMessageContaining("bear.resource.story.AlpsContractTest$OldBooking has phone, and Booking does not\n");
    }

    @ResourceUri("app://self/bookings")
    static class BookingsWithoutTheirAnswer {
        Resource<Void> onPost(Written written) {
            return Resource.empty();
        }
    }

    @Test
    void aStateNoLinkLeadsToIsNamed() {
        var contract = contract(new Slots(), new BookingsWithoutTheirAnswer(), new Booking(), new Cancel());
        assertThatThrownBy(contract::verify)
                .hasMessageContaining("goBooking is a transition, and no @Link has the rel\n")
                .hasMessageContaining("Booking is a state, and no @Link leads to its resource\n");

        contract.state("Booking", "app://self/booking").except("goBooking is a transition, and no @Link has the rel", "The mail to the patient has it");
        assertThatCode(contract::verify).doesNotThrowAnyException();
    }

    @Test
    void anExceptionIsOneDifferenceWithItsReasonAndDoesNotOutliveIt() {
        var contract = contract(new Slots(), new Bookings(), new Booking(), new Cancel());

        assertThatThrownBy(() -> contract.except("doBook", " ")).isInstanceOf(IllegalArgumentException.class);
        contract.except("doBook takes phone, and POST app://self/bookings does not", "The design is ahead");
        assertThatThrownBy(contract::verify).hasMessageContaining("remove the exception");
    }

    private static AlpsContract contract(Object... resources) {
        var registry = new ResourceRegistry();
        for (var resource : resources) {
            registry.register(resource.getClass(), () -> resource);
        }

        registry.verifyLinks();

        return new AlpsContract(registry, "contract/alps.json", "contract/json_schema/");
    }
}
