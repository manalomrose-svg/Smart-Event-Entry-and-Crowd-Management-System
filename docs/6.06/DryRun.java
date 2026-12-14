import java.time.*;
import java.util.*;
import java.util.function.*;

public class DryRun {
    static int pass = 0, fail = 0;
    static List<String> failures = new ArrayList<>();

    static void check(String id, String scenario, boolean ok, String detail) {
        System.out.printf("%-6s %-5s %s%n", id, ok ? "PASS" : "FAIL", scenario + (detail.isEmpty() ? "" : "  -> " + detail));
        if (ok) pass++; else { fail++; failures.add(id + ": " + scenario + " -> " + detail); }
    }
    static String refused(Runnable r) {
        try { r.run(); return null; } catch (RuntimeException e) { return e.getClass().getSimpleName() + ": " + e.getMessage(); }
    }
    static GuestList list(int n) {
        GuestList g = new GuestList();
        String[] a = {"Anna","Bella","Carla","Dina","Elena","Fiona","Gina","Hazel","Irene","Jane","Kara","Lara","Mina","Nora","Opal","Pia","Quin","Rose","Sara","Tina","Uma","Vera","Wilma","Xena","Yara","Zoey"};
        for (int i = 0; i < n; i++) {
            String first = a[i % a.length] + "x".repeat(i / a.length);
            g.addGuest(first + " Santos");
        }
        return g;
    }
    public static void main(String[] x) {
        LocalDate today = LocalDate.now();
        LocalDate future = today.plusDays(10);
        LocalTime noon = LocalTime.of(12, 0);

        // TC-01 / TC-02
        String e = refused(() -> new Guest("Hannah"));
        check("TC-01", "one-word guest name", e != null && e.contains("first name and a last name"), String.valueOf(e));
        e = refused(() -> new Guest("Ely Noid123"));
        check("TC-02", "guest name with numbers", e != null && e.contains("letters only"), String.valueOf(e));

        // TC-03
        e = refused(() -> new Event(future, noon, "wedding", 25));
        String e2 = refused(() -> new Event(future, noon, "wedding", 50));
        String e3 = refused(() -> new Event(future, noon, "wedding", 24));
        String e4 = refused(() -> new Event(future, noon, "wedding", 51));
        check("TC-03", "expected population 25-50 accepted, outside refused", e == null && e2 == null && e3 != null && e4 != null, "25:" + (e==null) + " 50:" + (e2==null) + " 24 refused:" + (e3!=null) + " 51 refused:" + (e4!=null));

        // TC-04
        e = refused(() -> new Event(today.minusDays(1), noon, "wedding", 30));
        check("TC-04", "event date/time in the past", e != null && e.contains("past"), String.valueOf(e));

        // TC-05
        AvailabilityChecker c = new AvailabilityChecker();
        AvailabilityChecker.BookingRequest r = c.requestBooking(today.plusDays(2), noon);
        check("TC-05", "request less than 3 days before", r.getStatus().toString().equals("DECLINED"), r.getStatus() + " / " + r.getReason());
        AvailabilityChecker.BookingRequest r3 = c.requestBooking(today.plusDays(3), LocalTime.of(9,0));
        check("TC-05b", "request exactly 3 days before is not auto-declined", !r3.getStatus().toString().equals("DECLINED"), r3.getStatus() + " / " + r3.getReason());

        // TC-06
        AvailabilityChecker c2 = new AvailabilityChecker();
        AvailabilityChecker.BookingRequest a1 = c2.requestBooking(future, noon);
        c2.approveRequest(future, noon);
        AvailabilityChecker.BookingRequest a2 = c2.requestBooking(future, noon);
        check("TC-06", "slot already booked", a2.getStatus().toString().equals("DECLINED"), a2.getStatus() + " / " + a2.getReason());

        // TC-07
        GuestList g24 = list(24);
        check("TC-07", "lock list of 24 guests (count=" + g24.getGuestCount() + ")", !g24.lockGuestList() && !g24.isLocked(), "locked=" + g24.isLocked());
        GuestList g25 = list(25);
        check("TC-07b", "lock list of 25 guests succeeds", g25.lockGuestList() && g25.isLocked(), "");
        check("TC-07c", "locked list refuses new guest", !g25.addGuest("Late Comer"), String.valueOf(g25.getAddGuestError("Late Comer")));

        // TC-08
        GuestList g = new GuestList();
        g.addGuest("Anna Santos");
        String err = g.getAddGuestError("anna santos");
        check("TC-08", "duplicate guest name", err != null && err.contains("already"), String.valueOf(err));

        // TC-10, 11, 12, 13 with a controller
        Staff staff = new Staff("12345", "Ken Avilla");
        GuestList gl = list(30);
        CrowdControl cc = new CrowdControl();
        EntryController ec = new EntryController(staff, gl, cc, 50);
        Guest anna = gl.findGuest("Anna Santos");
        // TC-10
        Guest stranger = new Guest("Zed Stranger");
        e = refused(() -> ec.requestEntry(stranger));
        boolean notListed = e != null && e.contains("not on the guest list");
        ec.denyEntry(stranger); ec.denyEntry(stranger);
        DeniedEntry d = ec.getDeniedEntries().get(0);
        check("TC-10", "unlisted guest denied and attempt recorded", notListed && ec.getDeniedEntries().size() == 1, "attempts=" + d.getAttempts());
        // TC-11
        ec.requestEntry(anna);
        e = refused(() -> ec.requestEntry(anna));
        check("TC-11", "guest already inside tries to enter again", e != null && e.contains("already REGISTERED"), String.valueOf(e));
        // TC-13
        Guest bella = gl.findGuest("Bella Santos");
        e = refused(() -> ec.processExit(bella));
        check("TC-13", "guest who never entered tries to leave", e != null && e.contains("Exit refused"), String.valueOf(e));

        // TC-12 with FIFO and Priority
        for (int mode = 0; mode < 2; mode++) {
            GuestList l = new GuestList();
            for (int i = 1; i <= 27; i++) l.addGuest("Guestaa" + (char)('a'+ (i % 26)) + " Name" + (char)('a' + (i/26)) + (char)('a'+i%26), false);
            // simpler deterministic names
            l = new GuestList();
            String[] ns = {"Aaron","Brian","Cedric","Dante","Edgar","Felix","Gerald","Harold","Ismael","Jerome","Kelvin","Leonel","Marvin","Nestor","Oscar","Peter","Quincy","Ronald","Samuel","Tomas","Ulysses","Victor","Walter","Xavier","Yusuf"};
            for (String n : ns) l.addGuest(n + " Cruz");
            l.addGuest("Late Standard", false);
            l.addGuest("Late Priority", true);
            CrowdControl c3 = new CrowdControl();
            EntryController e3c = new EntryController(new Staff("54321", "Staff Person"), l, c3, 25,
                    mode == 0 ? new FifoQueuePolicy() : new PriorityQueuePolicy());
            for (String n : ns) e3c.requestEntry(l.findGuest(n + " Cruz"));
            boolean s = e3c.requestEntry(l.findGuest("Late Standard Cruz".replace(" Cruz","")));
            boolean p = e3c.requestEntry(l.findGuest("Late Priority"));
            e3c.processExit(l.findGuest("Aaron Cruz"));
            String firstIn = l.findGuest("Late Standard").getStatus() == Status.REGISTERED ? "Late Standard" : (l.findGuest("Late Priority").getStatus() == Status.REGISTERED ? "Late Priority" : "nobody");
            String expect = mode == 0 ? "Late Standard" : "Late Priority";
            check("TC-12" + (mode == 0 ? "a" : "b"), (mode == 0 ? "FIFO" : "Priority") + " policy: next queued admitted on exit, count back to limit",
                  firstIn.equals(expect) && c3.getCurrentCount() == 25, "limit 25, admitted=" + firstIn + ", count=" + c3.getCurrentCount() + ", queue=" + e3c.getEntryQueue().getQueuedGuestNames());
        }

        // TC-14 alert levels with the policy limit chosen at start
        for (int lim : new int[]{50, 25}) {
            GuestList l = new GuestList();
            String[] ns = {"Aaron","Brian","Cedric","Dante","Edgar","Felix","Gerald","Harold","Ismael","Jerome","Kelvin","Leonel","Marvin","Nestor","Oscar","Peter","Quincy","Ronald","Samuel","Tomas","Ulysses","Victor","Walter","Xavier","Yusuf","Zander","Abel","Bruno","Caleb","Dario","Efren","Fidel","Gavin","Hugo","Ivan","Jasper","Kenji","Lucas","Mateo","Nolan","Oliver","Pedro","Quentin","Rafael","Simon","Tobias","Urbano","Vince","Wendell","Yohan"};
            for (String n : ns) l.addGuest(n + " Reyes");
            CrowdControl c4 = new CrowdControl(lim);
            EntryController e4c = new EntryController(new Staff("11111", "Staff Person"), l, c4, lim);
            String atEighty = null, atFull = null, below = null;
            int eighty = lim * 80 / 100;
            for (int i = 0; i < lim; i++) {
                e4c.requestEntry(l.findGuest(ns[i] + " Reyes"));
                int cnt = i + 1;
                if (cnt == eighty - 1) below = c4.getAlertStatus();
                if (cnt == eighty) atEighty = c4.getAlertStatus();
                if (cnt == lim) atFull = c4.getAlertStatus();
            }
            boolean ok = "GREEN".equals(below) && "YELLOW".equals(atEighty) && "RED".equals(atFull);
            check("TC-14" + (lim == 50 ? "a" : "b"), "alert levels with limit " + lim + " (80% = " + eighty + ")", ok,
                  "below80=" + below + " at80=" + atEighty + " atLimit=" + atFull);
        }

        // TC-15 reservation number
        Staff st = new Staff("22222", "Staff Person");
        int refusedCount = 0;
        for (String bad : new String[]{"WRONG", "00000ZZ", "123"}) {
            try { st.enterReservationNumber(bad); if (!"00000ZZ".equals(bad)) {} } catch (IllegalArgumentException ex) { refusedCount++; }
        }
        check("TC-15", "malformed reservation numbers refused by Staff.enterReservationNumber (3rd is well-formed but wrong)", refusedCount == 2, "refused " + refusedCount + " of 3 (the well-formed wrong number is compared in Main.verifyReservation)");

        // TC-16 age
        e = refused(() -> new Customer("Hannah Madraso", "Tabaco", -5, "09123456789"));
        check("TC-16", "customer age negative refused", e != null, String.valueOf(e));
        e = refused(() -> new Customer("Hannah Madraso", "Tabaco", 0, "09123456789"));
        check("TC-16b", "customer age 0 refused", e != null, String.valueOf(e));

        // TC-17 staff id
        for (String id : new String[]{"123456", "12AB", "123", "1", "12345"}) {
            String res = refused(() -> new Staff(id, "Staff Person"));
            System.out.println("       staff id '" + id + "' -> " + (res == null ? "accepted" : "refused"));
        }
        e = refused(() -> new Staff("123456", "Staff Person"));
        e2 = refused(() -> new Staff("12AB", "Staff Person"));
        e3 = refused(() -> new Staff("123", "Staff Person"));
        check("TC-17", "staff ID with >5 digits or letters refused", e != null && e2 != null, "123456:" + (e != null) + " 12AB:" + (e2 != null));
        System.out.println("NOTE   TC-17 wording says 1-5 digits; program requires exactly 5 digits ('123' -> " + (e3 == null ? "accepted" : "refused") + ")");

        // TC-18 staff name
        e = refused(() -> new Staff("12345", "Hannah123"));
        e2 = refused(() -> new Staff("12345", "Hannah@"));
        e3 = refused(() -> new Staff("12345", "Hannah Madraso"));
        check("TC-18", "staff name with numbers/special characters refused", e != null && e2 != null && e3 == null, "Hannah123:" + (e!=null) + " Hannah@:" + (e2!=null) + " valid:" + (e3==null));

        // Should items
        // 02 ReducedLoadCapacityPolicy never below 25
        Event ev = new Event(future, noon, "wedding", 28);
        int rl = new ReducedLoadCapacityPolicy(10).getLimit(ev);
        check("SHD-02", "reduced load policy never below 25 (28 - 10)", rl == 25, "limit=" + rl);
        int cap = new CappedCapacityPolicy(30).getLimit(new Event(future, noon, "wedding", 45));
        check("SHD-01", "venue cap policy lowers limit (cap 30, expected 45)", cap == 30, "limit=" + cap);

        // 06 guest list max
        GuestList big = new GuestList();
        for (int i = 0; i < 60; i++) big.addGuest("Guest" + (char)('a'+i/26) + (char)('a'+i%26) + " Lastname" + (char)('a'+i/26) + (char)('a'+i%26));
        check("SHD-06", "guest list capped at 50", big.getGuestCount() == 50, "count=" + big.getGuestCount());

        System.out.println("\nSUMMARY: " + pass + " passed, " + fail + " failed");
        for (String f : failures) System.out.println("  FAIL " + f);
    }
}
