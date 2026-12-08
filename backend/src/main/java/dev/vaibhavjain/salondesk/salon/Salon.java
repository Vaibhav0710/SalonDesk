package dev.vaibhavjain.salondesk.salon;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A salon using SalonDesk, with its booking settings. */
@Entity
@Table(name = "salon")
public class Salon {

    // Starting booking settings; the owner can change them later. Same values as the column defaults in V1.
    static final int DEFAULT_SLOT_STEP_MIN = 15;
    static final int DEFAULT_BOOKING_WINDOW_DAYS = 30;
    static final int DEFAULT_MIN_NOTICE_MIN = 60;
    static final int DEFAULT_PENDING_EXPIRY_MIN = 120;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String slug;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String phone;

    private String address;

    @Column(nullable = false)
    private String timezone;

    @Column(name = "slot_step_min", nullable = false)
    private int slotStepMin;

    @Column(name = "booking_window_days", nullable = false)
    private int bookingWindowDays;

    @Column(name = "min_notice_min", nullable = false)
    private int minNoticeMin;

    @Column(name = "auto_confirm", nullable = false)
    private boolean autoConfirm;

    @Column(name = "pending_expiry_min", nullable = false)
    private int pendingExpiryMin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SalonStatus status;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Salon() {
        // for JPA
    }

    /** A new active salon with the default booking settings. */
    public static Salon create(String name, String slug, String phone, String address, String timezone) {
        Salon salon = new Salon();
        salon.name = name;
        salon.slug = slug;
        salon.phone = phone;
        salon.address = address;
        salon.timezone = timezone;
        salon.slotStepMin = DEFAULT_SLOT_STEP_MIN;
        salon.bookingWindowDays = DEFAULT_BOOKING_WINDOW_DAYS;
        salon.minNoticeMin = DEFAULT_MIN_NOTICE_MIN;
        salon.autoConfirm = true;
        salon.pendingExpiryMin = DEFAULT_PENDING_EXPIRY_MIN;
        salon.status = SalonStatus.ACTIVE;
        return salon;
    }

    /** Updates the owner-editable profile and booking settings. */
    public void updateSettings(String name, String phone, String address, int slotStepMin,
            int bookingWindowDays, int minNoticeMin, boolean autoConfirm, int pendingExpiryMin) {
        this.name = name;
        this.phone = phone;
        this.address = address;
        this.slotStepMin = slotStepMin;
        this.bookingWindowDays = bookingWindowDays;
        this.minNoticeMin = minNoticeMin;
        this.autoConfirm = autoConfirm;
        this.pendingExpiryMin = pendingExpiryMin;
    }

    public UUID getId() {
        return id;
    }

    public String getSlug() {
        return slug;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public String getAddress() {
        return address;
    }

    public String getTimezone() {
        return timezone;
    }

    public int getSlotStepMin() {
        return slotStepMin;
    }

    public int getBookingWindowDays() {
        return bookingWindowDays;
    }

    public int getMinNoticeMin() {
        return minNoticeMin;
    }

    public boolean isAutoConfirm() {
        return autoConfirm;
    }

    public int getPendingExpiryMin() {
        return pendingExpiryMin;
    }

    public SalonStatus getStatus() {
        return status;
    }
}
