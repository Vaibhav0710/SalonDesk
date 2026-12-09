package dev.vaibhavjain.salondesk.salon;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.vaibhavjain.salondesk.salon.dto.PublicSalonResponse;

/** Public salon endpoints (open in SecurityConfig under /api/public/**). */
@RestController
@RequestMapping("/api/public/salons")
public class PublicSalonController {

    private final PublicSalonService publicSalons;

    public PublicSalonController(PublicSalonService publicSalons) {
        this.publicSalons = publicSalons;
    }

    @GetMapping("/{slug}")
    public PublicSalonResponse get(@PathVariable String slug) {
        return publicSalons.getPublicSalon(slug);
    }
}
