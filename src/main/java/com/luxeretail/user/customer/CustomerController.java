package com.luxeretail.user.customer;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/customers")
public class CustomerController {

    private final CustomerService customerService;

    private final CustomerRemovalService removal;

    public CustomerController(CustomerService customerService, CustomerRemovalService removal) {
        this.removal = removal;
        this.customerService = customerService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    @ResponseStatus(HttpStatus.CREATED)
    public Customer createCustomer(@Valid @RequestBody CustomerDtos.CreateCustomerRequest request) {
        return customerService.createCustomer(request);
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<Customer> listCustomers() {
        return customerService.listCustomers();
    }

    @GetMapping("/{customerId}")
    @PreAuthorize("@customerAccess.read(authentication, #customerId)")
    public Customer getCustomer(@PathVariable String customerId) {
        return customerService.getCustomer(customerId);
    }

    @PatchMapping("/{customerId}")
    @PreAuthorize("@customerAccess.write(authentication, #customerId)")
    public Customer updateCustomer(
            @PathVariable String customerId,
            @Valid @RequestBody CustomerDtos.UpdateCustomerRequest request
    ) {
        return customerService.updateCustomer(customerId, request);
    }

    @DeleteMapping("/{customerId}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCustomer(@PathVariable String customerId) {
        removal.remove(customerId);
    }

    @PostMapping("/{customerId}/addresses")
    @PreAuthorize("@customerAccess.write(authentication, #customerId)")
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerAddress addAddress(
            @PathVariable String customerId,
            @Valid @RequestBody CustomerDtos.UpsertAddressRequest request
    ) {
        return customerService.addAddress(customerId, request);
    }

    @GetMapping("/{customerId}/addresses")
    @PreAuthorize("@customerAccess.read(authentication, #customerId)")
    public List<CustomerAddress> listAddresses(@PathVariable String customerId) {
        return customerService.listAddresses(customerId);
    }

    @GetMapping("/{customerId}/addresses/{addressId}")
    @PreAuthorize("@customerAccess.read(authentication, #customerId)")
    public CustomerAddress getAddress(
            @PathVariable String customerId,
            @PathVariable String addressId
    ) {
        return customerService.getAddress(customerId, addressId);
    }

    @PutMapping("/{customerId}/addresses/{addressId}")
    @PreAuthorize("@customerAccess.write(authentication, #customerId)")
    public CustomerAddress updateAddress(
            @PathVariable String customerId,
            @PathVariable String addressId,
            @Valid @RequestBody CustomerDtos.UpsertAddressRequest request
    ) {
        return customerService.updateAddress(customerId, addressId, request);
    }

    @DeleteMapping("/{customerId}/addresses/{addressId}")
    @PreAuthorize("@customerAccess.write(authentication, #customerId)")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAddress(
            @PathVariable String customerId,
            @PathVariable String addressId
    ) {
        customerService.deleteAddress(customerId, addressId);
    }
}
