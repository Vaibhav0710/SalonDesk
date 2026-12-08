package dev.vaibhavjain.salondesk.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.vaibhavjain.salondesk.catalog.dto.ServiceRequest;
import dev.vaibhavjain.salondesk.platform.error.ApiException;
import dev.vaibhavjain.salondesk.platform.error.NotFoundException;

class CatalogServiceTest {

    private final ServiceItemRepository repository = mock(ServiceItemRepository.class);
    private final CatalogService catalog = new CatalogService(repository);

    @Test
    void findActiveForSalonThrowsWhenAnyIdBelongsToAnotherSalon() {
        UUID salonId = UUID.randomUUID();
        UUID ownServiceId = UUID.randomUUID();
        UUID otherSalonServiceId = UUID.randomUUID();
        ServiceItem ownService = ServiceItem.create(salonId, "Haircut", "Hair", 40000L, 30);
        when(repository.findBySalonIdAndIdInAndActiveTrue(salonId, Set.of(ownServiceId, otherSalonServiceId)))
                .thenReturn(List.of(ownService));

        assertThatThrownBy(() -> catalog.findActiveForSalon(salonId, List.of(ownServiceId, otherSalonServiceId)))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void findActiveForSalonReturnsServicesWhenAllMatchIncludingDuplicates() {
        UUID salonId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        ServiceItem item = ServiceItem.create(salonId, "Haircut", "Hair", 40000L, 30);
        when(repository.findBySalonIdAndIdInAndActiveTrue(salonId, Set.of(serviceId)))
                .thenReturn(List.of(item));

        List<ServiceItem> found = catalog.findActiveForSalon(salonId, List.of(serviceId, serviceId));

        assertThat(found).containsExactly(item);
    }

    @Test
    void findActiveForSalonReturnsEmptyListWhenIdsEmpty() {
        UUID salonId = UUID.randomUUID();

        assertThat(catalog.findActiveForSalon(salonId, List.of())).isEmpty();
        verifyNoInteractions(repository);
    }

    @Test
    void createRejectsMoreThanTwoDecimalsAndInvalidDurationStep() {
        UUID salonId = UUID.randomUUID();

        assertThatThrownBy(() -> catalog.create(salonId,
                new ServiceRequest("Haircut", "Hair", new BigDecimal("10.123"), 30)))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("INVALID_PRICE");

        assertThatThrownBy(() -> catalog.create(salonId,
                new ServiceRequest("Haircut", "Hair", new BigDecimal("100"), 12)))
                .isInstanceOf(ApiException.class)
                .extracting("code").isEqualTo("INVALID_DURATION");
    }
}
