public class CrowdControl {
    private int currentCount;
    private final int maximumCapacity;
    private String alertStatus;

    public CrowdControl() {
        this(50);
    }

    // Task 6.06 fix: the alert levels must follow the capacity limit chosen for the event
    // (expected population or venue cap), not a fixed 50.
    public CrowdControl(int maximumCapacity) {
        if (maximumCapacity < 1 || maximumCapacity > 50) {
            throw new IllegalArgumentException("Maximum capacity must be 1 to 50.");
        }
        this.currentCount = 0;
        this.maximumCapacity = maximumCapacity;
        this.alertStatus = "GREEN";
    }

    public int getCurrentCount() {
        return currentCount;
    }

    public int getMaximumCapacity() {
        return maximumCapacity;
    }

    public String getAlertStatus() {
        return alertStatus;
    }

    public void addGuest() {
        // Task 2.02: refuse an entry when the venue is already full.
        if (isLimitReached()) {
            throw new IllegalStateException("Cannot add guest: maximum capacity of "
                    + maximumCapacity + " has been reached");
        }
        currentCount++;
        updateAlert();
    }

    public void subtractGuest() {
        // Refuse an exit when nobody is inside.
        if (currentCount <= 0) {
            throw new IllegalStateException("Cannot subtract guest: no guests are inside");
        }
        currentCount--;
        updateAlert();
    }

    public boolean checkCapacity() {
        return currentCount < maximumCapacity;
    }

    public boolean isLimitReached() {
        return currentCount >= maximumCapacity;
    }

    public void showAlert() {
        System.out.println("Crowd alert: " + alertStatus
                + " (" + currentCount + "/" + maximumCapacity + ")");
    }

    // GREEN: below 80% | YELLOW: 80% or more | RED: full.
    private void updateAlert() {
        if (currentCount >= maximumCapacity) {
            alertStatus = "RED";
        } else if (currentCount * 100 >= maximumCapacity * 80) {
            alertStatus = "YELLOW";
        } else {
            alertStatus = "GREEN";
        }
    }
}