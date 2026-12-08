package dev.vaibhavjain.salondesk.platform.error;

import org.springframework.http.HttpStatus;

/** The request clashes with the current state, for example a slot that was just booked. */
public class ConflictException extends ApiException {

    public ConflictException(String code, String message) {
        super(HttpStatus.CONFLICT, code, message);
    }
}
