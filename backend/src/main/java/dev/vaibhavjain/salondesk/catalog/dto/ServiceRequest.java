package dev.vaibhavjain.salondesk.catalog.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Input to create or update a salon service (FR3). Price is accepted in rupees with up to 2 decimals. */
public record ServiceRequest(
        @NotBlank @Size(max = 80) String name,
        @Size(max = 80) String category,
        @NotNull @DecimalMin("0") @DecimalMax("100000") BigDecimal priceRupees,
        @Min(5) @Max(480) int durationMin) {}
