import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class EntryController {
    private final Staff staff;
    private final GuestList guestList;
    private final CrowdControl crowdCounter;
    private EntryRecord entryRecord;
    private DeniedEntry deniedEntry;
    private final int limit;
    private final EntryQueue entryQueue;
    private final Map<String, EntryRecord> records = new LinkedHashMap<>();
    private final List<DeniedEntry> deniedEntries = new ArrayList<>();

    public EntryController(Staff staff, GuestList guestList, CrowdControl crowdCounter, int limit) {
        this(staff, guestList, crowdCounter, limit, new FifoQueuePolicy());
    }

    public EntryController(Staff staff, GuestList guestList, CrowdControl crowdCounter,
                           int limit, QueuePolicy queuePolicy) {
        if (limit < 1 || limit > 50) {
            throw new IllegalArgumentException("Limit must be 25 to 50.");
        }
        if (staff == null) {
            throw new NullPointerException("Staff cannot be null.");
        }
        this.staff = staff;
        if (guestList == null) {
            throw new NullPointerException("Guest list cannot be null.");
        }
        this.guestList = guestList;
        if (crowdCounter == null) {
            throw new NullPointerException("Crowd counter cannot be null.");
        }
        this.crowdCounter = crowdCounter;
        this.limit = limit;
        this.entryQueue = new EntryQueue(queuePolicy);
        staff.assignController(this);
    }

    public Staff getStaff() {
        return staff;
    }

    public GuestList getGuestList() {
        return guestList;
    }

    public CrowdControl getCrowdCounter() {
        return crowdCounter;
    }

    public EntryRecord getEntryRecord() {
        return entryRecord;
    }

    public DeniedEntry getDeniedEntry() {
        return deniedEntry;
    }

    public List<DeniedEntry> getDeniedEntries() {
        return Collections.unmodifiableList(deniedEntries);
    }

    public List<EntryRecord> getEntryRecords() {
        return new ArrayList<>(records.values());
    }

    public int getLimit() { return limit; }

    public EntryQueue getEntryQueue() { return entryQueue; }

    /**
     * Main entry request: if capacity is full, place the guest in the configured queue.
     * Returns true when admitted immediately and false when queued.
     */
    public boolean requestEntry(Guest guest) {
        validateGuest(guest);
        if (!checkGuestName(guest.getName())) {
            throw new IllegalStateException("Entry refused: guest is not on the guest list.");
        }
        if (guest.getStatus() != Status.NOT_REGISTERED) {
            throw new IllegalStateException("Entry refused: guest is already " + guest.getStatus() + ".");
        }
        if (isLimitReached()) {
            entryQueue.enqueue(guest);
            return false;
        }
        allowEntry(guest);
        return true;
    }

    private void admitNextQueuedGuest() {
        if (isLimitReached() || entryQueue.isEmpty()) return;
        Guest next = entryQueue.dequeue();
        if (next != null && next.getStatus() == Status.NOT_REGISTERED) allowEntry(next);
    }

    public boolean checkGuestName(String name) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Guest name cannot be null or empty.");
        }
        return guestList.checkGuestName(name.trim());
    }

    public void allowEntry(Guest guest) {
        validateGuest(guest);

        if (!checkGuestName(guest.getName())) {
            throw new IllegalStateException("Entry refused: guest is not on the guest list.");
        }
        if (isLimitReached()) {
            throw new IllegalStateException("Entry refused: the crowd limit of " + limit + " is reached.");
        }

        if (guest.getStatus() != Status.NOT_REGISTERED) {
            throw new IllegalStateException("Entry refused: guest is already " + guest.getStatus() + ".");
        }

        crowdCounter.addGuest();
        guest.register();

        EntryRecord record = new EntryRecord(guest.getName());
        records.put(key(guest.getName()), record);
        this.entryRecord = record;
    }

    // Staff typed a reservation number; check it against the real reservation.
    public boolean verifyReservationNumber(Reservation reservation, String number) {
        if (reservation == null) {
            throw new IllegalArgumentException("Reservation cannot be null.");
        }
        if (number == null || number.trim().isEmpty()) {
            return false;
        }
        return reservation.getReservationNumber().equalsIgnoreCase(number.trim());
    }

    public EntryRecord processExit(Guest guest) {
        validateGuest(guest);
        EntryRecord record = records.get(key(guest.getName()));
        if (record == null) {
            throw new IllegalStateException("Exit refused: this guest has no entry record.");
        }
        if (!guest.markExited()) {
            throw new IllegalStateException("Exit refused: only a REGISTERED guest can exit. Current status: "
                    + guest.getStatus() + ".");
        }
        record.recordTimeOut();
        crowdCounter.subtractGuest();
        admitNextQueuedGuest();
        return record;
    }

    private String key(String name) {
        return name.trim().toLowerCase();
    }

    public void denyEntry( Guest guest) {
        validateGuest(guest);

        // Works for names not on the guest list too. Repeat attempts add to the same entry.
        DeniedEntry entry = null;
        for (DeniedEntry e : deniedEntries) {
            if (e.getName().equalsIgnoreCase(guest.getName().trim())) {
                entry = e;
            }
        }
        if (entry == null) {
            entry = new DeniedEntry(guest.getName());
            deniedEntries.add(entry);
        }
        entry.recordDeniedAttempt();
        this.deniedEntry = entry;
    }

    public boolean isLimitReached() {
        int count = crowdCounter.getCurrentCount();
        if (count >= limit) {
            return true;
        }
        return crowdCounter.isLimitReached();
    }

    // Shared check so no state-changing method skips validation.
    private void validateGuest(Guest guest) {
        if (guest == null) {
            throw new IllegalArgumentException("Guest cannot be null.");
        }
        String guestName = guest.getName();
        if (guestName == null || guestName.trim().isEmpty()) {
            throw new IllegalArgumentException("Guest name cannot be null or empty.");
        }
    }

}

