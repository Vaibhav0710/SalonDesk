package dev.vaibhavjain.salondesk.platform.error;

import org.springframework.http.HttpStatus;

/** An expected error whose message is safe to show to the user. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public ApiException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
