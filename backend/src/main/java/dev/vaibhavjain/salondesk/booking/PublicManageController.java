package dev.vaibhavjain.salondesk.booking;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.vaibhavjain.salondesk.booking.dto.BookingView;

/** Public manage-link endpoints for viewing and cancelling a booking (FR9). */
@RestController
@RequestMapping("/api/public/bookings/{token}")
public class PublicManageController {

    private final BookingService bookings;

    public PublicManageController(BookingService bookings) {
        this.bookings = bookings;
    }

    @GetMapping
    public BookingView view(@PathVariable String token) {
        return bookings.view(token);
    }

    @PostMapping("/cancel")
    public BookingView cancel(@PathVariable String token) {
        return bookings.cancelByCustomer(token);
    }
}
