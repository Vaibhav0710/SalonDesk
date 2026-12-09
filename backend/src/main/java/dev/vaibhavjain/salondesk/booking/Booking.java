package dev.vaibhavjain.salondesk.booking;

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
import jakarta.persistence.Version;

/** An appointment with one stylist at a salon. */
@Entity
@Table(name = "booking")
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "salon_id", nullable = false)
    private UUID salonId;

    @Column(name = "staff_id", nullable = false)
    private UUID staffId;

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BookingSource source;

    @Column(name = "total_paise", nullable = false)
    private long totalPaise;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "manage_token_hash")
    private String manageTokenHash;

    private String notes;

    @Version
    @Column(nullable = false)
    private long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Booking() {
        // for JPA
    }

    public static Booking createOnline(
            UUID salonId,
            UUID staffId,
            UUID customerId,
            Instant startsAt,
            Instant endsAt,
            BookingStatus status,
            long totalPaise,
            Instant expiresAt,
            String manageTokenHash,
            String notes) {
        Booking booking = new Booking();
        booking.salonId = salonId;
        booking.staffId = staffId;
        booking.customerId = customerId;
        booking.startsAt = startsAt;
        booking.endsAt = endsAt;
        booking.status = status;
        booking.source = BookingSource.ONLINE;
        booking.totalPaise = totalPaise;
        booking.expiresAt = expiresAt;
        booking.manageTokenHash = manageTokenHash;
        booking.notes = notes;
        return booking;
    }

    public void cancel() {
        this.status = BookingStatus.CANCELLED;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSalonId() {
        return salonId;
    }

    public UUID getStaffId() {
        return staffId;
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public BookingStatus getStatus() {
        return status;
    }

    public BookingSource getSource() {
        return source;
    }

    public long getTotalPaise() {
        return totalPaise;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public String getManageTokenHash() {
        return manageTokenHash;
    }

    public String getNotes() {
        return notes;
    }

    public long getVersion() {
        return version;
    }
}
