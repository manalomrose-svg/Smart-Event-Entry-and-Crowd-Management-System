/**
 * Task 4.04 extension example: a new capacity rule added as a separate class.
 * No existing application class needs to be edited to define this policy.
 */
public class ReducedLoadCapacityPolicy implements CapacityPolicy {
    private final int reduction;

    public ReducedLoadCapacityPolicy(int reduction) {
        if (reduction < 0) throw new IllegalArgumentException("Reduction cannot be negative.");
        this.reduction = reduction;
    }

    @Override
    public int getLimit(Event event) {
        if (event == null) throw new IllegalArgumentException("Event cannot be null.");
        return Math.max(25, event.getExpectedPopulation() - reduction);
    }

    @Override
    public String getPolicyName() {
        return "Reduced load (-" + reduction + ")";
    }
}
