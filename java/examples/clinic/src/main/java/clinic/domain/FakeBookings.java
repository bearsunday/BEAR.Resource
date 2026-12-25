package clinic.domain;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** The bookings in memory. For one user at a time. */
@Component
@Profile("fake")
class FakeBookings implements BookingQuery, BookingCommand, SampleData {
    private final Map<String, Booking> bookings = new LinkedHashMap<>();
    private final Map<String, Integer> patients = new HashMap<>();
    private final FakeData data;

    FakeBookings(FakeData data) {
        this.data = data;
        reset();
    }

    @Override
    public final void reset() {
        bookings.clear();
        patients.clear();
        for (var row : data.bookings()) {
            bookings.put(row.booking().bookingId(), row.booking());
            patients.put(row.booking().bookingId(), row.patientId());
        }
    }

    @Override
    public Optional<Booking> item(String bookingId) {
        return Optional.ofNullable(bookings.get(bookingId));
    }

    @Override
    public Optional<Booking> itemOf(String bookingId, int patientId) {
        return item(bookingId).filter(booking -> Objects.equals(patients.get(bookingId), patientId));
    }

    @Override
    public List<Booking> listOf(int patientId) {
        return bookings.values().stream()
                .filter(booking -> Objects.equals(patients.get(booking.bookingId()), patientId))
                .sorted(Comparator.comparing(Booking::date).thenComparing(Booking::time).reversed())
                .toList();
    }

    @Override
    public List<Booking> day(LocalDate date) {
        return bookings.values().stream()
                .filter(booking -> booking.date().equals(date) && booking.status() != BookingStatus.CANCELLED)
                .sorted(Comparator.comparing(Booking::time).thenComparing(Booking::doctorId))
                .toList();
    }

    @Override
    public int add(
            String bookingId,
            int doctorId,
            int patientId,
            LocalDate date,
            String time,
            String patientName,
            String phone,
            String symptoms,
            @Nullable String medicine) {
        if (day(date).stream().anyMatch(booking -> booking.doctorId() == doctorId && booking.time().equals(time))) {
            return 0;
        }

        var doctorName = data.doctors().stream().filter(doctor -> doctor.doctorId() == doctorId).findFirst().orElseThrow().doctorName();
        bookings.put(bookingId, new Booking(
                bookingId, doctorId, doctorName, date, time, patientName, phone, symptoms, medicine, BookingStatus.BOOKED));

        patients.put(bookingId, patientId);

        return 1;
    }

    @Override
    public int cancel(String bookingId) {
        return change(bookingId, booking -> booking.status() == BookingStatus.BOOKED, BookingStatus.CANCELLED);
    }

    @Override
    public int arrive(String bookingId, LocalDate today) {
        return change(
                bookingId, booking -> booking.status() == BookingStatus.BOOKED && booking.date().equals(today), BookingStatus.ARRIVED);
    }

    @Override
    public int finish(String bookingId) {
        return change(bookingId, booking -> booking.status() == BookingStatus.ARRIVED, BookingStatus.FINISHED);
    }

    private int change(String bookingId, Predicate<Booking> condition, BookingStatus status) {
        var found = item(bookingId).filter(condition);
        found.ifPresent(booking -> bookings.put(bookingId, new Booking(
                bookingId, booking.doctorId(), booking.doctorName(), booking.date(), booking.time(), booking.patientName(), booking.phone(),
                booking.symptoms(), booking.medicine(), status)));

        return found.isPresent() ? 1 : 0;
    }
}
