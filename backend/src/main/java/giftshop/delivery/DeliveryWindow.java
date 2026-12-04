package giftshop.delivery;

/** The part of the day a gift is delivered in. Matches the delivery_window column of orders. */
public enum DeliveryWindow {
    MORNING("Morning (9 am – 12 noon)", 9),
    AFTERNOON("Afternoon (12 – 4 pm)", 12),
    EVENING("Evening (4 – 8 pm)", 16),
    ANYTIME("Any time (9 am – 8 pm)", 9);

    private final String label;
    private final int startHour;

    DeliveryWindow(String label, int startHour) {
        this.label = label;
        this.startHour = startHour;
    }

    public String label() {
        return label;
    }

    int startHour() {
        return startHour;
    }
}
