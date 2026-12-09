package dev.vaibhavjain.salondesk.booking;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import dev.vaibhavjain.salondesk.booking.dto.BookingConfirmation;
import dev.vaibhavjain.salondesk.booking.dto.CreateBookingRequest;
import jakarta.validation.Valid;

/** Public endpoint for customers to book an appointment online (FR8). */
@RestController
@RequestMapping("/api/public/salons/{slug}/bookings")
public class PublicBookingController {

    private final BookingService bookings;

    public PublicBookingController(BookingService bookings) {
        this.bookings = bookings;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BookingConfirmation create(@PathVariable String slug, @Valid @RequestBody CreateBookingRequest body) {
        return bookings.createOnline(slug, body);
    }
}
