package dev.vaibhavjain.salondesk.booking;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Snapshot of a booked service at booking time so later menu edits never alter past bookings. */
@Entity
@Table(name = "booking_item")
public class BookingItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "booking_id", nullable = false)
    private UUID bookingId;

    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    @Column(name = "service_name", nullable = false)
    private String serviceName;

    @Column(name = "price_paise", nullable = false)
    private long pricePaise;

    @Column(name = "duration_min", nullable = false)
    private int durationMin;

    @Column(nullable = false)
    private int position;

    protected BookingItem() {
        // for JPA
    }

    public static BookingItem of(
            UUID bookingId, UUID serviceId, String serviceName, long pricePaise, int durationMin, int position) {
        BookingItem item = new BookingItem();
        item.bookingId = bookingId;
        item.serviceId = serviceId;
        item.serviceName = serviceName;
        item.pricePaise = pricePaise;
        item.durationMin = durationMin;
        item.position = position;
        return item;
    }

    public UUID getId() {
        return id;
    }

    public UUID getBookingId() {
        return bookingId;
    }

    public UUID getServiceId() {
        return serviceId;
    }

    public String getServiceName() {
        return serviceName;
    }

    public long getPricePaise() {
        return pricePaise;
    }

    public int getDurationMin() {
        return durationMin;
    }

    public int getPosition() {
        return position;
    }
}
