import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Shared "inbox" between CustomerMain and StaffMain. Because the two mains are
 * separate programs, requests are saved in a text file (event_requests.txt).
 * Both mains must be run from the same folder so they read the same file.
 */
public class RequestStore {
    public static final String PENDING = "PENDING";
    public static final String APPROVED = "APPROVED";
    public static final String DECLINED = "DECLINED";

    /** One reservation request, from submission until approved or declined. */
    public static class Entry {
        public int id;
        public String customerName;
        public String address;
        public int age;
        public String contact;
        public String eventType;
        public LocalDate date;
        public LocalTime time;
        public int capacity;
        public List<String> guests = new ArrayList<>();
        public List<String> guestNumbers = new ArrayList<>(); // same order as guests
        public String status = PENDING;
        public String note = "";
        public String reservationNumber = "";                 // the customer's own number

        String toLine() {
            List<String> cleanGuests = new ArrayList<>();
            for (String g : guests) {
                cleanGuests.add(clean(g));
            }
            return String.join("|",
                    String.valueOf(id), clean(customerName), clean(address), String.valueOf(age),
                    clean(contact), clean(eventType), date.toString(), time.toString(),
                    String.valueOf(capacity), String.join(";", cleanGuests), status,
                    clean(note), clean(reservationNumber), String.join(";", guestNumbers));
        }

        static Entry fromLine(String line) {
            try {
                String[] p = line.split("\\|", -1);
                if (p.length < 14) {
                    return null;
                }
                Entry e = new Entry();
                e.id = Integer.parseInt(p[0]);
                e.customerName = p[1];
                e.address = p[2];
                e.age = Integer.parseInt(p[3]);
                e.contact = p[4];
                e.eventType = p[5];
                e.date = LocalDate.parse(p[6]);
                e.time = LocalTime.parse(p[7]);
                e.capacity = Integer.parseInt(p[8]);
                e.guests = splitList(p[9]);
                e.status = p[10];
                e.note = p[11];
                e.reservationNumber = p[12];
                e.guestNumbers = splitList(p[13]);
                return e;
            } catch (RuntimeException ex) {
                return null; // unreadable line is skipped
            }
        }
    }

    private final Path file;

    public RequestStore() {
        this(Paths.get("event_requests.txt"));
    }

    public RequestStore(Path file) {
        this.file = file;
    }

    public synchronized List<Entry> loadAll() throws IOException {
        List<Entry> list = new ArrayList<>();
        if (!Files.exists(file)) {
            return list;
        }
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (line.trim().isEmpty()) {
                continue;
            }
            Entry e = Entry.fromLine(line);
            if (e != null) {
                list.add(e);
            }
        }
        return list;
    }

    /** Saves a new request and gives it the next request number. */
    public synchronized Entry add(Entry entry) throws IOException {
        List<Entry> all = loadAll();
        int max = 0;
        for (Entry e : all) {
            max = Math.max(max, e.id);
        }
        entry.id = max + 1;
        all.add(entry);
        writeAll(all);
        return entry;
    }

    /** Replaces the saved request that has the same id. */
    public synchronized void update(Entry entry) throws IOException {
        List<Entry> all = loadAll();
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).id == entry.id) {
                all.set(i, entry);
                break;
            }
        }
        writeAll(all);
    }

    public synchronized Entry find(int id) throws IOException {
        for (Entry e : loadAll()) {
            if (e.id == id) {
                return e;
            }
        }
        return null;
    }

    /** Date/time rows of approved requests, in the same shape SmartEventApp.restoreBookedSlots expects. */
    public List<String[]> approvedSlotRows() throws IOException {
        List<String[]> rows = new ArrayList<>();
        for (Entry e : loadAll()) {
            if (APPROVED.equals(e.status)) {
                rows.add(new String[] {e.date.toString(), e.time.toString()});
            }
        }
        return rows;
    }

    /** Every reservation number already issued (customer and guests), so new ones never repeat. */
    public List<String> allReservationNumbers() throws IOException {
        List<String> numbers = new ArrayList<>();
        for (Entry e : loadAll()) {
            if (!e.reservationNumber.isEmpty()) {
                numbers.add(e.reservationNumber);
            }
            numbers.addAll(e.guestNumbers);
        }
        return numbers;
    }

    private void writeAll(List<Entry> entries) throws IOException {
        List<String> lines = new ArrayList<>();
        for (Entry e : entries) {
            lines.add(e.toLine());
        }
        Files.write(file, lines, StandardCharsets.UTF_8);
    }

    private static List<String> splitList(String s) {
        return s.isEmpty() ? new ArrayList<>() : new ArrayList<>(Arrays.asList(s.split(";")));
    }

    // Keeps the file format safe: no separators or line breaks inside a field.
    private static String clean(String s) {
        if (s == null) {
            return "";
        }
        return s.replace('|', '/').replace(';', ',').replace('\n', ' ').replace('\r', ' ').trim();
    }
}