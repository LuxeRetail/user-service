package com.luxeretail.user.security;

import com.luxeretail.user.rbac.RbacRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/** Resolve ownership from the persisted identity link, never from client headers. */
@Component("customerAccess")
public class CustomerAccess {
    private final RbacRepository repository;

    public CustomerAccess(RbacRepository repository) { this.repository = repository; }

    public boolean read(Authentication authentication, String customerId) {
        return authority(authentication, "ROLE_SERVICE")
                || authority(authentication, SecurityConfig.SCOPE_CUSTOMERS_READ)
                || write(authentication, customerId);
    }

    public boolean write(Authentication authentication, String customerId) {
        if (authority(authentication, "ROLE_ADMIN") || authority(authentication, "ROLE_STAFF")) { return true; }
        if (authentication == null || !authentication.isAuthenticated()) { return false; }
        var current = SecurityConfig.currentUser(authentication);
        return repository.findPrincipal(current.principalKey())
                .filter(link -> "ACTIVE".equals(link.getStatus()) && "CUSTOMER".equals(link.getProfileType())
                        && customerId.equals(link.getProfileId())).isPresent();
    }

    private boolean authority(Authentication authentication, String authority) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(value -> authority.equals(value.getAuthority()));
    }
}
