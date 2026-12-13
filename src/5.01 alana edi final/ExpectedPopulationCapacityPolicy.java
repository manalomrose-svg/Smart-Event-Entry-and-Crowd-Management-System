/** Uses the event's expected population as the operational entry limit. */
public class ExpectedPopulationCapacityPolicy implements CapacityPolicy {
    @Override public int getLimit(Event event) {
        if (event == null) throw new IllegalArgumentException("Event cannot be null.");
        return event.getExpectedPopulation();
    }
    @Override public String getPolicyName() { return "Expected population"; }
}
