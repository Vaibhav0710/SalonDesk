package dev.vaibhavjain.salondesk.catalog;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.vaibhavjain.salondesk.catalog.dto.ServiceRequest;
import dev.vaibhavjain.salondesk.catalog.dto.ServiceResponse;
import dev.vaibhavjain.salondesk.platform.error.ApiException;
import dev.vaibhavjain.salondesk.platform.error.NotFoundException;
import dev.vaibhavjain.salondesk.platform.money.Paise;

/** Manages a salon's service menu and resolves active services for staff and bookings. */
@Service
public class CatalogService {

    private static final Logger log = LoggerFactory.getLogger(CatalogService.class);
    private static final int MIN_DURATION_MIN = 5;
    private static final int MAX_DURATION_MIN = 480;
    private static final int DURATION_STEP_MIN = 5;

    private final ServiceItemRepository services;

    public CatalogService(ServiceItemRepository services) {
        this.services = services;
    }

    @Transactional(readOnly = true)
    public List<ServiceResponse> list(UUID salonId) {
        return services.findBySalonIdOrderByActiveDescNameAsc(salonId).stream()
                .map(CatalogService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ServiceResponse> listActive(UUID salonId) {
        return services.findBySalonIdAndActiveTrueOrderByNameAsc(salonId).stream()
                .map(CatalogService::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ServiceResponse get(UUID salonId, UUID serviceId) {
        return toResponse(loadOwned(salonId, serviceId));
    }

    @Transactional
    public ServiceResponse create(UUID salonId, ServiceRequest request) {
        long pricePaise = toPaise(request.priceRupees());
        validateDuration(request.durationMin());
        ServiceItem saved = services.save(ServiceItem.create(
                salonId,
                request.name().trim(),
                blankToNull(request.category()),
                pricePaise,
                request.durationMin()));
        log.info("Created service {} in salon {}", saved.getId(), salonId);
        return toResponse(saved);
    }

    @Transactional
    public ServiceResponse update(UUID salonId, UUID serviceId, ServiceRequest request) {
        long pricePaise = toPaise(request.priceRupees());
        validateDuration(request.durationMin());
        ServiceItem item = loadOwned(salonId, serviceId);
        item.update(
                request.name().trim(),
                blankToNull(request.category()),
                pricePaise,
                request.durationMin());
        log.info("Updated service {} in salon {}", serviceId, salonId);
        return toResponse(item);
    }

    @Transactional
    public ServiceResponse deactivate(UUID salonId, UUID serviceId) {
        ServiceItem item = loadOwned(salonId, serviceId);
        item.deactivate();
        log.info("Deactivated service {} in salon {}", serviceId, salonId);
        return toResponse(item);
    }

    @Transactional
    public ServiceResponse activate(UUID salonId, UUID serviceId) {
        ServiceItem item = loadOwned(salonId, serviceId);
        item.activate();
        log.info("Activated service {} in salon {}", serviceId, salonId);
        return toResponse(item);
    }

    /**
     * Loads all requested active services belonging to {@code salonId}. Throws 404 if any id is missing,
     * inactive or belongs to another salon.
     */
    @Transactional(readOnly = true)
    public List<ServiceItem> findActiveForSalon(UUID salonId, Collection<UUID> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        if (ids.stream().anyMatch(Objects::isNull)) {
            throw new NotFoundException("Service");
        }
        Set<UUID> distinctIds = Set.copyOf(ids);
        List<ServiceItem> found = services.findBySalonIdAndIdInAndActiveTrue(salonId, distinctIds);
        if (found.size() != distinctIds.size()) {
            throw new NotFoundException("Service");
        }
        return found;
    }

    private ServiceItem loadOwned(UUID salonId, UUID serviceId) {
        return services.findByIdAndSalonId(serviceId, salonId)
                .orElseThrow(() -> new NotFoundException("Service"));
    }

    private static long toPaise(BigDecimal priceRupees) {
        try {
            return Paise.ofRupees(priceRupees).value();
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PRICE",
                    "Price cannot be negative and can have at most two decimals.");
        }
    }

    private static void validateDuration(int durationMin) {
        if (durationMin < MIN_DURATION_MIN || durationMin > MAX_DURATION_MIN || durationMin % DURATION_STEP_MIN != 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DURATION",
                    "Duration must be between 5 and 480 minutes in steps of 5.");
        }
    }

    private static ServiceResponse toResponse(ServiceItem item) {
        return new ServiceResponse(
                item.getId(),
                item.getName(),
                item.getCategory(),
                item.getPricePaise(),
                item.getDurationMin(),
                item.isActive());
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
