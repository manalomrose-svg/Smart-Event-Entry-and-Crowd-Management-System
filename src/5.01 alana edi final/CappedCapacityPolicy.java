/** Applies an additional venue cap without changing the event's expected population. */
public class CappedCapacityPolicy implements CapacityPolicy {
    private final int venueCap;
    public CappedCapacityPolicy(int venueCap) {
        if (venueCap < 1 || venueCap > 50) throw new IllegalArgumentException("Venue cap must be 1 to 50.");
        this.venueCap = venueCap;
    }
    @Override public int getLimit(Event event) {
        if (event == null) throw new IllegalArgumentException("Event cannot be null.");
        return Math.min(event.getExpectedPopulation(), venueCap);
    }
    @Override public String getPolicyName() { return "Capped venue capacity (" + venueCap + ")"; }
}
