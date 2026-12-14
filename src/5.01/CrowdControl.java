public class CrowdControl {
    private int currentCount;
    private final int maximumCapacity;
    private String alertStatus;

    public CrowdControl() {
        currentCount = 0;
        maximumCapacity = 50;
        alertStatus = "GREEN";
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