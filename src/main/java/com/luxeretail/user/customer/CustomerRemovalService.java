package com.luxeretail.user.customer;

import com.luxeretail.user.common.ApiException;
import com.luxeretail.user.rbac.RbacRepository;
import org.springframework.stereotype.Service;

/** Permanent removal. The gateway also refuses it while the customer has orders. */
@Service
public class CustomerRemovalService {
    private final CustomerRepository customers;
    private final CustomerAddressRepository addresses;
    private final RbacRepository identities;

    public CustomerRemovalService(CustomerRepository customers, CustomerAddressRepository addresses,
                                  RbacRepository identities) {
        this.customers = customers;
        this.addresses = addresses;
        this.identities = identities;
    }

    public void remove(String customerId) {
        var customer = customers.findById(customerId)
                .orElseThrow(() -> ApiException.notFound("Customer not found: " + customerId));
        if (!identities.findPrincipalsByProfileId(customerId).isEmpty()) {
            throw ApiException.conflict("This customer has a sign-in account and cannot be deleted.");
        }
        addresses.findByCustomerId(customerId).forEach(address -> addresses.delete(customerId, address.getAddressId()));
        customers.delete(customer);
    }
}
