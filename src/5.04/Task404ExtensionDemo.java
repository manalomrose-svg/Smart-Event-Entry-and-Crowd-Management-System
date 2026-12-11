import java.time.LocalDate;
import java.time.LocalTime;

/** Demonstrates adding a new policy type without changing EntryController or Main. */
public class Task404ExtensionDemo {
    public static void main(String[] args) {
        Event event = new Event(LocalDate.now().plusDays(1), LocalTime.of(19, 0), "Demo Event", 35);
        CapacityPolicy newRule = new ReducedLoadCapacityPolicy(5);
        System.out.println("New rule: " + newRule.getPolicyName());
        System.out.println("Calculated limit: " + newRule.getLimit(event));
    }
}
