package com.luxeretail.user.customer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.luxeretail.user.common.ApiException;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CustomerAddressRepository addressRepository;

    private CustomerService customerService;

    @BeforeEach
    void setUp() {
        customerService = new CustomerService(customerRepository, addressRepository);
    }

    @Test
    void createCustomer_normalizesEmailAndSetsDefaults() {
        when(customerRepository.findByContactEmail("alice@example.com")).thenReturn(Optional.empty());
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> inv.getArgument(0));

        Customer created = customerService.createCustomer(new CustomerDtos.CreateCustomerRequest(
                "Alice", "Silva", "ALICE@Example.com", "+94771234567", null, true
        ));

        assertThat(created.getCustomerId()).startsWith("cust_");
        assertThat(created.getContactEmail()).isEqualTo("alice@example.com");
        assertThat(created.getLocale()).isEqualTo("en-US");
        assertThat(created.getStatus()).isEqualTo("ACTIVE");
        assertThat(created.getMarketingOptIn()).isTrue();
    }

    @Test
    void createCustomer_rejectsDuplicateEmail() {
        Customer existing = new Customer();
        existing.setCustomerId("cust_1");
        existing.setContactEmail("alice@example.com");
        when(customerRepository.findByContactEmail("alice@example.com")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> customerService.createCustomer(new CustomerDtos.CreateCustomerRequest(
                "Alice", "Silva", "alice@example.com", null, "en-US", false
        ))).isInstanceOf(ApiException.class);
    }

    @Test
    void addFirstAddress_setsDefaultShippingAddress() {
        Customer customer = new Customer();
        customer.setCustomerId("cust_1");
        when(customerRepository.findById("cust_1")).thenReturn(Optional.of(customer));
        when(addressRepository.save(any(CustomerAddress.class))).thenAnswer(inv -> inv.getArgument(0));
        when(customerRepository.save(any(Customer.class))).thenAnswer(inv -> inv.getArgument(0));

        CustomerAddress saved = customerService.addAddress("cust_1", new CustomerDtos.UpsertAddressRequest(
                "Home", "Alice Silva", "+94771234567", "123 Galle Rd", null, "Colombo", "WP", "00300", "lk", false
        ));

        assertThat(saved.getAddressId()).startsWith("addr_");
        assertThat(saved.getCountryCode()).isEqualTo("LK");
        assertThat(customer.getDefaultShippingAddressId()).isEqualTo(saved.getAddressId());
        verify(customerRepository).save(customer);
    }
}
