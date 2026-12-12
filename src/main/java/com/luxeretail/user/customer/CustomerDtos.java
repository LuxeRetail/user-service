package com.luxeretail.user.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class CustomerDtos {

    private CustomerDtos() {
    }

    public record CreateCustomerRequest(
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName,
            @NotBlank @Email @Size(max = 255) String contactEmail,
            @Size(max = 32) String phoneE164,
            @Size(max = 16) String locale,
            Boolean marketingOptIn
    ) {
    }

    public record UpdateCustomerRequest(
            @Size(max = 100) String firstName,
            @Size(max = 100) String lastName,
            @Email @Size(max = 255) String contactEmail,
            @Size(max = 32) String phoneE164,
            @Size(max = 16) String locale,
            @Size(max = 32) String status,
            String defaultShippingAddressId,
            Boolean marketingOptIn
    ) {
    }

    public record UpsertAddressRequest(
            @Size(max = 64) String label,
            @NotBlank @Size(max = 150) String recipientName,
            @Size(max = 32) String phoneE164,
            @NotBlank @Size(max = 200) String line1,
            @Size(max = 200) String line2,
            @NotBlank @Size(max = 100) String city,
            @Size(max = 100) String region,
            @NotBlank @Size(max = 32) String postalCode,
            @NotBlank @jakarta.validation.constraints.Pattern(regexp = "[A-Za-z]{2}") String countryCode,
            Boolean setAsDefaultShipping
    ) {
    }
}
