package dev.vaibhavjain.salondesk.staff.dto;

/** Returned once when creating a staff login so the owner can hand over the temporary password. */
public record StaffLoginResponse(String email, String temporaryPassword) {}
