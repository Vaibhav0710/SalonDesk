package dev.vaibhavjain.salondesk.staff;

import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

/** Link between a stylist and a service they perform. */
@Entity
@Table(name = "staff_service")
@IdClass(StaffServiceLink.LinkId.class)
public class StaffServiceLink {

    @Id
    @Column(name = "staff_id", nullable = false)
    private UUID staffId;

    @Id
    @Column(name = "service_id", nullable = false)
    private UUID serviceId;

    protected StaffServiceLink() {
        // for JPA
    }

    public StaffServiceLink(UUID staffId, UUID serviceId) {
        this.staffId = staffId;
        this.serviceId = serviceId;
    }

    public UUID getStaffId() {
        return staffId;
    }

    public UUID getServiceId() {
        return serviceId;
    }

    public static class LinkId implements Serializable {

        private UUID staffId;
        private UUID serviceId;

        public LinkId() {
            // for JPA
        }

        public LinkId(UUID staffId, UUID serviceId) {
            this.staffId = staffId;
            this.serviceId = serviceId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) {
                return true;
            }
            if (!(o instanceof LinkId other)) {
                return false;
            }
            return Objects.equals(staffId, other.staffId) && Objects.equals(serviceId, other.serviceId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(staffId, serviceId);
        }
    }
}
