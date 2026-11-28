import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
 
// Starter class. Agree on the booking and time-slot rules before integration.
public class AvailabilityChecker {
    private final List<String> bookedSlots;
 
    public AvailabilityChecker() {
        bookedSlots = new ArrayList<>();
    }
 
    public List<String> getBookedSlots() {
        List<String> copy = new ArrayList<>(bookedSlots);
        return Collections.unmodifiableList(copy);
    }
 
    public boolean checkAvailability(LocalDate date, LocalTime slot) {
        validateDateAndSlot(date, slot);
        return !bookedSlots.contains(toKey(date, slot));
    }
 
    public void blockSlot(LocalDate date, LocalTime slot) {
        validateDateAndSlot(date, slot);
        if (!checkAvailability(date, slot)) {
            throw new IllegalStateException("Slot " + toKey(date, slot) + " is already booked.");
        }
        bookedSlots.add(toKey(date, slot));
    }
 
    private String toKey(LocalDate date, LocalTime slot) {
        return date + " " + slot.withSecond(0).withNano(0);
    }

    // Task 2.02: one shared check, so no method can skip validation.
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
 