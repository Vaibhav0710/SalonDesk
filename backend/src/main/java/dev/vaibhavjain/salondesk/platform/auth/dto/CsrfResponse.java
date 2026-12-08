package dev.vaibhavjain.salondesk.platform.auth.dto;

/** The CSRF token the web app must send back in the named header on every POST, PUT, PATCH and DELETE. */
public record CsrfResponse(String headerName, String token) {}
