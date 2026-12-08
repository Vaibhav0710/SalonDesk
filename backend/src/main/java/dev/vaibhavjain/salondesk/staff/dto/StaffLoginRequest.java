package dev.vaibhavjain.salondesk.staff.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Owner enters the stylist's email to create their login (FR5). */
public record StaffLoginRequest(@NotBlank @Email @Size(max = 254) String email) {}
