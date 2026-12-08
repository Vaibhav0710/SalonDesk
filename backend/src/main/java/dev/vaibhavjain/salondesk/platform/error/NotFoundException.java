package dev.vaibhavjain.salondesk.platform.error;

import org.springframework.http.HttpStatus;

/** Something the caller asked for does not exist (or belongs to another salon). */
public class NotFoundException extends ApiException {

    public NotFoundException(String what) {
        super(HttpStatus.NOT_FOUND, "NOT_FOUND", what + " not found.");
    }
}
