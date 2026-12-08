package dev.vaibhavjain.salondesk.platform.error;

/** The JSON body of every error response: a stable code for the app and a message for people. */
public record ApiError(String code, String message) {}
