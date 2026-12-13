import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AvailabilityChecker {

    // Booking must be requested at least this many days before the event.
    public static final int MIN_DAYS_BEFORE = 3;

    public enum BookingStatus { PENDING, APPROVED, DECLINED }

    public static class BookingRequest {
        private final LocalDate date;
        private final LocalTime slot;
        private BookingStatus status;
        private String reason;

        private BookingRequest(LocalDate date, LocalTime slot, BookingStatus status, String reason) {
            this.date = date;
            this.slot = slot;
            this.status = status;
            this.reason = reason;
        }

        public LocalDate getDate() { return date; }
        public LocalTime getSlot() { return slot; }
        public BookingStatus getStatus() { return status; }
        public String getReason() { return reason; }

        @Override
        public String toString() {
            return status + " (" + date + " " + slot + ")" + (reason == null ? "" : " - " + reason);
        }
    }

    private final List<String> bookedSlots;                 // approved bookings only
    private final Map<String, BookingRequest> requests;     // all requests by key

    public AvailabilityChecker() {
        bookedSlots = new ArrayList<>();
        requests = new LinkedHashMap<>();
    }

    public List<String> getBookedSlots() {
        List<String> copy = new ArrayList<>(bookedSlots);
        return Collections.unmodifiableList(copy);
    }

    public List<BookingRequest> getPendingRequests() {
        List<BookingRequest> pending = new ArrayList<>();
        for (BookingRequest r : requests.values()) {
            if (r.status == BookingStatus.PENDING) {
                pending.add(r);
            }
        }
        return Collections.unmodifiableList(pending);
    }

    public boolean checkAvailability(LocalDate date, LocalTime slot) {
        validateDateAndSlot(date, slot);
        return !bookedSlots.contains(toKey(date, slot));
    }

    // Tells the user whether the date and time they entered is occupied or not.
    public String getAvailabilityStatus(LocalDate date, LocalTime slot) {
        String when = toKey(date, slot);
        return checkAvailability(date, slot)
                ? "Available: " + when + " is open for booking."
                : "Occupied: " + when + " is already booked.";
    }

    // ---------- Booking request flow ----------

    /**
     * User submits a booking request.
     * - Less than 3 days before the event  -> automatically DECLINED.
     * - Slot already booked                -> automatically DECLINED.
     * - Otherwise                          -> PENDING, waiting for approve/decline.
     */
    public BookingRequest requestBooking(LocalDate date, LocalTime slot) {
        validateDateAndSlot(date, slot);
        String key = toKey(date, slot);

        BookingRequest existing = requests.get(key);
        if (existing != null && existing.status == BookingStatus.PENDING) {
            throw new IllegalStateException("A request for " + key + " is already pending.");
        }

        BookingRequest request;
        if (daysUntil(date) < MIN_DAYS_BEFORE) {
            request = new BookingRequest(date, slot, BookingStatus.DECLINED,
                    "Auto-declined: bookings must be made at least " + MIN_DAYS_BEFORE + " days before the event.");
        } else if (!checkAvailability(date, slot)) {
            request = new BookingRequest(date, slot, BookingStatus.DECLINED,
                    "Auto-declined: " + key + " is already booked.");
        } else {
            request = new BookingRequest(date, slot, BookingStatus.PENDING, null);
        }

        requests.put(key, request);
        return request;
    }

    // Admin approves a pending request.
    public BookingRequest approveRequest(LocalDate date, LocalTime slot) {
        BookingRequest request = getPendingOrThrow(date, slot);
        String key = toKey(date, slot);

        // Safety check: slot may have been taken while the request was pending.
        if (bookedSlots.contains(key)) {
            request.status = BookingStatus.DECLINED;
            request.reason = "Auto-declined: " + key + " was booked by someone else.";
            return request;
        }

        bookedSlots.add(key);
        request.status = BookingStatus.APPROVED;
        return request;
    }

    // Admin declines a pending request.
    public BookingRequest declineRequest(LocalDate date, LocalTime slot, String reason) {
        BookingRequest request = getPendingOrThrow(date, slot);
        request.status = BookingStatus.DECLINED;
        request.reason = (reason == null || reason.isBlank()) ? "Declined by admin." : reason;
        return request;
    }

    // Direct block (admin only), skips the request flow.
    public void blockSlot(LocalDate date, LocalTime slot) {
        validateDateAndSlot(date, slot);
        if (!checkAvailability(date, slot)) {
            throw new IllegalStateException("Slot " + toKey(date, slot) + " is already booked.");
        }
        bookedSlots.add(toKey(date, slot));
    }

    // ---------- Event verification ----------

    // Verification during the event: the slot must be booked AND today must be the event date.
    public boolean verifyEventInProgress(LocalDate date, LocalTime slot) {
        validateDateAndSlot(date, slot);
        return bookedSlots.contains(toKey(date, slot)) && date.equals(LocalDate.now());
    }

    // Same check, but returns a message explaining the result.
    public String getEventVerificationMessage(LocalDate date, LocalTime slot) {
        validateDateAndSlot(date, slot);
        String when = toKey(date, slot);
        if (!bookedSlots.contains(when)) {
            return "Not verified: " + when + " has no booking.";
        }
        if (!date.equals(LocalDate.now())) {
            return "Not verified: the event on " + when + " is not happening today.";
        }
        return "Verified: the event on " + when + " is happening today.";
    }

    // ---------- Helpers ----------

    private BookingRequest getPendingOrThrow(LocalDate date, LocalTime slot) {
        validateDateAndSlot(date, slot);
        BookingRequest request = requests.get(toKey(date, slot));
        if (request == null || request.status != BookingStatus.PENDING) {
            throw new IllegalStateException("No pending request for " + toKey(date, slot) + ".");
        }
        return request;
    }

    private long daysUntil(LocalDate date) {
        return ChronoUnit.DAYS.between(LocalDate.now(), date);
    }

    private String toKey(LocalDate date, LocalTime slot) {
        return date + " " + slot.withSecond(0).withNano(0);
    }

    // One shared check, so no method can skip validation.
    private void validateDateAndSlot(LocalDate date, LocalTime slot) {
        if (date == null) {
            throw new IllegalArgumentException("Date cannot be null");
        }
        if (slot == null) {
            throw new IllegalArgumentException("Time slot cannot be null");
        }
        if (date.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Date cannot be in the past");
        }
    }
}