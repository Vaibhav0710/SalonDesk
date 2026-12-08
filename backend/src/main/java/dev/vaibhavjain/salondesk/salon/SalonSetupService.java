package dev.vaibhavjain.salondesk.salon;

import java.time.DateTimeException;
import java.time.ZoneId;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.vaibhavjain.salondesk.platform.auth.AccountService;
import dev.vaibhavjain.salondesk.platform.auth.AccountService.NewAccount;
import dev.vaibhavjain.salondesk.platform.error.ApiException;
import dev.vaibhavjain.salondesk.platform.error.ConflictException;
import dev.vaibhavjain.salondesk.platform.tenant.SalonMember;
import dev.vaibhavjain.salondesk.platform.tenant.SalonMemberRepository;
import dev.vaibhavjain.salondesk.salon.dto.CreateSalonRequest;
import dev.vaibhavjain.salondesk.salon.dto.SalonCreatedResponse;

/** Sets up a new salon together with its owner's login (FR1). All or nothing. */
@Service
public class SalonSetupService {

    private static final Logger log = LoggerFactory.getLogger(SalonSetupService.class);
    private static final String DEFAULT_TIMEZONE = "Asia/Kolkata";

    private final SalonRepository salons;
    private final SalonMemberRepository members;
    private final AccountService accounts;

    public SalonSetupService(SalonRepository salons, SalonMemberRepository members, AccountService accounts) {
        this.salons = salons;
        this.members = members;
        this.accounts = accounts;
    }

    @Transactional
    public SalonCreatedResponse createSalon(CreateSalonRequest request) {
        String timezone = validTimezone(request.timezone());
        if (salons.existsBySlug(request.slug())) {
            throw new ConflictException("SLUG_TAKEN", "This salon link is already in use.");
        }
        accounts.requireEmailFree(request.ownerEmail());

        Salon salon = salons.save(Salon.create(request.name().trim(), request.slug(), request.phone(),
                blankToNull(request.address()), timezone));
        NewAccount owner = accounts.createWithTemporaryPassword(request.ownerEmail(), request.ownerName());
        members.save(SalonMember.owner(salon.getId(), owner.userId()));

        log.info("Created salon {} with owner user {}", salon.getId(), owner.userId());
        return new SalonCreatedResponse(salon.getId(), salon.getSlug(), owner.email(), owner.temporaryPassword());
    }

    private static String validTimezone(String timezone) {
        if (timezone == null || timezone.isBlank()) {
            return DEFAULT_TIMEZONE;
        }
        try {
            return ZoneId.of(timezone.trim()).getId();
        } catch (DateTimeException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TIMEZONE", "This timezone is not known.");
        }
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text.trim();
    }
}
