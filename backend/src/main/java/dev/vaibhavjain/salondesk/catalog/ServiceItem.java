package dev.vaibhavjain.salondesk.catalog;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A service offered by a salon (FR3). Deactivated rather than deleted so past bookings keep their link. */
@Entity
@Table(name = "service")
public class ServiceItem {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "salon_id", nullable = false)
    private UUID salonId;

    @Column(nullable = false)
    private String name;

    private String category;

    @Column(name = "price_paise", nullable = false)
    private long pricePaise;

    @Column(name = "duration_min", nullable = false)
    private int durationMin;

    @Column(nullable = false)
    private boolean active;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected ServiceItem() {
        // for JPA
    }

    public static ServiceItem create(UUID salonId, String name, String category, long pricePaise, int durationMin) {
        ServiceItem item = new ServiceItem();
        item.salonId = salonId;
        item.name = name;
        item.category = category;
        item.pricePaise = pricePaise;
        item.durationMin = durationMin;
        item.active = true;
        return item;
    }

    public void update(String name, String category, long pricePaise, int durationMin) {
        this.name = name;
        this.category = category;
        this.pricePaise = pricePaise;
        this.durationMin = durationMin;
    }

    public void deactivate() {
        this.active = false;
    }

    public void activate() {
        this.active = true;
    }

    public UUID getId() {
        return id;
    }

    public UUID getSalonId() {
        return salonId;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public long getPricePaise() {
        return pricePaise;
    }

    public int getDurationMin() {
        return durationMin;
    }

    public boolean isActive() {
        return active;
    }
}
