public final class QueuedGuest {
    private final Guest guest;
    private final long sequence;
    public QueuedGuest(Guest guest, long sequence) {
        if (guest == null) throw new IllegalArgumentException("Guest cannot be null.");
        this.guest = guest; this.sequence = sequence;
    }
    public Guest getGuest() { return guest; }
    public long getSequence() { return sequence; }
}
