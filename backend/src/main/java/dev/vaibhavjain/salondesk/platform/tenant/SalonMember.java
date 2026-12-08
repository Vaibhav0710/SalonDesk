package dev.vaibhavjain.salondesk.platform.tenant;

import java.time.Instant;
import java.util.UUID;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Links a login to the salon it belongs to. One salon per login in v1. */
@Entity
@Table(name = "salon_member")
public class SalonMember {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "salon_id", nullable = false)
    private UUID salonId;

    @Column(name = "user_id", nullable = false)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MemberRole role;

    /** Set for staff logins only: the stylist this login belongs to. */
    @Column(name = "staff_id")
    private UUID staffId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected SalonMember() {
        // for JPA
    }

    public static SalonMember owner(UUID salonId, UUID userId) {
        SalonMember member = new SalonMember();
        member.salonId = salonId;
        member.userId = userId;
        member.role = MemberRole.OWNER;
        return member;
    }

    public static SalonMember staff(UUID salonId, UUID userId, UUID staffId) {
        SalonMember member = new SalonMember();
        member.salonId = salonId;
        member.userId = userId;
        member.role = MemberRole.STAFF;
        member.staffId = staffId;
        return member;
    }

    public UUID getSalonId() {
        return salonId;
    }

    public UUID getUserId() {
        return userId;
    }

    public MemberRole getRole() {
        return role;
    }

    public UUID getStaffId() {
        return staffId;
    }
}
