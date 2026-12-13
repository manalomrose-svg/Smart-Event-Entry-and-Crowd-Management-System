public interface CapacityPolicy {
    int getLimit(Event event);
    String getPolicyName();
}
