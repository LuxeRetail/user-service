package com.luxeretail.user.customer;

import com.luxeretail.user.common.ApiException;
import com.luxeretail.user.common.IdGenerator;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final CustomerAddressRepository addressRepository;

    public CustomerService(CustomerRepository customerRepository, CustomerAddressRepository addressRepository) {
        this.customerRepository = customerRepository;
        this.addressRepository = addressRepository;
    }

    public Customer createCustomer(CustomerDtos.CreateCustomerRequest req) {
        return customerRepository.save(prepareCustomer(req));
    }

    public Customer prepareCustomer(CustomerDtos.CreateCustomerRequest req) {
        String normalizedEmail = req.contactEmail().trim().toLowerCase();
        customerRepository.findByContactEmail(normalizedEmail).ifPresent(existing -> {
            throw ApiException.conflict("Customer already exists with contact_email: " + normalizedEmail);
        });

        String now = IdGenerator.nowIso();
        Customer customer = new Customer();
        customer.setCustomerId(IdGenerator.nextId("cust"));
        customer.setFirstName(req.firstName().trim());
        customer.setLastName(req.lastName().trim());
        customer.setContactEmail(normalizedEmail);
        customer.setPhoneE164(req.phoneE164());
        customer.setLocale(req.locale() != null && !req.locale().isBlank() ? req.locale().trim() : "en-US");
        customer.setStatus("ACTIVE");
        customer.setMarketingOptIn(Boolean.TRUE.equals(req.marketingOptIn()));
        customer.setCreatedAt(now);
        customer.setUpdatedAt(now);
        return customer;
    }

    public Customer getCustomer(String customerId) {
        return customerRepository.findById(customerId)
                .orElseThrow(() -> ApiException.notFound("Customer not found: " + customerId));
    }

    public List<Customer> listCustomers() {
        return customerRepository.findAll();
    }

    public Customer updateCustomer(String customerId, CustomerDtos.UpdateCustomerRequest req) {
        Customer customer = getCustomer(customerId);
        if (req.firstName() != null && !req.firstName().isBlank()) {
            customer.setFirstName(req.firstName().trim());
        }
        if (req.lastName() != null && !req.lastName().isBlank()) {
            customer.setLastName(req.lastName().trim());
        }
        if (req.contactEmail() != null && !req.contactEmail().isBlank()) {
            String normalizedEmail = req.contactEmail().trim().toLowerCase();
            if (!normalizedEmail.equalsIgnoreCase(customer.getContactEmail())) {
                customerRepository.findByContactEmail(normalizedEmail).ifPresent(existing -> {
                    throw ApiException.conflict("Customer already exists with contact_email: " + normalizedEmail);
                });
                customer.setContactEmail(normalizedEmail);
            }
        }
        if (req.phoneE164() != null) {
            customer.setPhoneE164(req.phoneE164());
        }
        if (req.locale() != null && !req.locale().isBlank()) {
            customer.setLocale(req.locale().trim());
        }
        if (req.status() != null && !req.status().isBlank()) {
            customer.setStatus(req.status().trim().toUpperCase());
        }
        if (req.defaultShippingAddressId() != null) {
            if (!req.defaultShippingAddressId().isBlank()) {
                getAddress(customerId, req.defaultShippingAddressId());
                customer.setDefaultShippingAddressId(req.defaultShippingAddressId());
            } else {
                customer.setDefaultShippingAddressId(null);
            }
        }
        if (req.marketingOptIn() != null) {
            customer.setMarketingOptIn(req.marketingOptIn());
        }
        customer.setUpdatedAt(IdGenerator.nowIso());
        return customerRepository.save(customer);
    }

    public CustomerAddress addAddress(String customerId, CustomerDtos.UpsertAddressRequest req) {
        Customer customer = getCustomer(customerId);
        String now = IdGenerator.nowIso();

        CustomerAddress address = new CustomerAddress();
        address.setCustomerId(customerId);
        address.setAddressId(IdGenerator.nextId("addr"));
        applyAddressFields(address, req, now);
        if (Boolean.TRUE.equals(req.setAsDefaultShipping()) || customer.getDefaultShippingAddressId() == null) {
            customer.setDefaultShippingAddressId(address.getAddressId());
            customer.setUpdatedAt(now);
            addressRepository.saveWithCustomer(address, customer);
        } else {
            addressRepository.save(address);
        }
        return address;
    }

    public List<CustomerAddress> listAddresses(String customerId) {
        getCustomer(customerId);
        return addressRepository.findByCustomerId(customerId);
    }

    public CustomerAddress getAddress(String customerId, String addressId) {
        return addressRepository.findById(customerId, addressId)
                .orElseThrow(() -> ApiException.notFound(
                        "Address not found: " + addressId + " for customer: " + customerId));
    }

    public CustomerAddress updateAddress(String customerId, String addressId, CustomerDtos.UpsertAddressRequest req) {
        Customer customer = getCustomer(customerId);
        CustomerAddress address = getAddress(customerId, addressId);
        String now = IdGenerator.nowIso();

        applyAddressFields(address, req, now);
        if (Boolean.TRUE.equals(req.setAsDefaultShipping())) {
            customer.setDefaultShippingAddressId(addressId);
            customer.setUpdatedAt(now);
            addressRepository.saveWithCustomer(address, customer);
        } else {
            addressRepository.save(address);
        }
        return address;
    }

    public void deleteAddress(String customerId, String addressId) {
        Customer customer = getCustomer(customerId);
        getAddress(customerId, addressId);
        if (addressId.equals(customer.getDefaultShippingAddressId())) {
            customer.setDefaultShippingAddressId(null);
        }
        customer.setUpdatedAt(IdGenerator.nowIso());
        addressRepository.deleteWithCustomer(customerId, addressId, customer);
    }

    private void applyAddressFields(CustomerAddress address, CustomerDtos.UpsertAddressRequest req, String now) {
        address.setLabel(req.label());
        address.setRecipientName(req.recipientName().trim());
        address.setPhoneE164(req.phoneE164());
        address.setLine1(req.line1().trim());
        address.setLine2(req.line2());
        address.setCity(req.city().trim());
        address.setRegion(req.region());
        address.setPostalCode(req.postalCode().trim());
        address.setCountryCode(req.countryCode().trim().toUpperCase());
        address.setUpdatedAt(now);
    }
}
