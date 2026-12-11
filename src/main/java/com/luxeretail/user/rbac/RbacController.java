package com.luxeretail.user.rbac;

import com.luxeretail.user.customer.CustomerDtos;
import com.luxeretail.user.security.SecurityConfig;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class RbacController {

    private final RbacService rbacService;

    public RbacController(RbacService rbacService) {
        this.rbacService = rbacService;
    }

    @GetMapping("/me")
    public RbacDtos.MeResponse me(Authentication authentication) {
        return rbacService.resolveMe(SecurityConfig.currentUser(authentication));
    }

    @PostMapping("/me/customer")
    @ResponseStatus(HttpStatus.CREATED)
    public RbacDtos.MeResponse onboardCustomer(
            @Valid @RequestBody CustomerDtos.CreateCustomerRequest request,
            Authentication authentication
    ) {
        return rbacService.onboardCurrentCustomer(SecurityConfig.currentUser(authentication), request);
    }

    @PostMapping("/roles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public Role createRole(@Valid @RequestBody RbacDtos.CreateRoleRequest request) {
        return rbacService.createRole(request);
    }

    @GetMapping("/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public List<Role> listRoles() {
        return rbacService.listRoles();
    }

    @GetMapping("/roles/{roleCode}")
    @PreAuthorize("hasRole('ADMIN')")
    public RbacDtos.RoleWithPermissions getRole(@PathVariable String roleCode) {
        return rbacService.getRoleWithPermissions(roleCode);
    }

    @PostMapping("/roles/{roleCode}/permissions")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public RolePermission addPermission(
            @PathVariable String roleCode,
            @Valid @RequestBody RbacDtos.AddPermissionRequest request
    ) {
        return rbacService.addPermission(roleCode, request.permissionCode());
    }

    @DeleteMapping("/roles/{roleCode}/permissions/{permissionCode}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void removePermission(
            @PathVariable String roleCode,
            @PathVariable String permissionCode
    ) {
        rbacService.removePermission(roleCode, permissionCode);
    }

    @PostMapping("/principals")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public AuthPrincipal linkPrincipal(
            @Valid @RequestBody RbacDtos.LinkPrincipalRequest request,
            Authentication authentication
    ) {
        return rbacService.linkPrincipal(request, SecurityConfig.currentUser(authentication).principalKey());
    }

    @GetMapping("/principals")
    @PreAuthorize("hasRole('ADMIN')")
    public AuthPrincipal getPrincipal(@RequestParam String principalKey) {
        return rbacService.getPrincipal(principalKey);
    }

    @GetMapping("/principals/by-profile/{profileId}")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AuthPrincipal> findByProfileId(@PathVariable String profileId) {
        return rbacService.findPrincipalsByProfileId(profileId);
    }

    @PatchMapping("/principals/status")
    @PreAuthorize("hasRole('ADMIN')")
    public AuthPrincipal updatePrincipalStatus(
            @Valid @RequestBody RbacDtos.UpdatePrincipalStatusRequest request,
            Authentication authentication
    ) {
        return rbacService.updatePrincipalStatus(
                request.principalKey(),
                request.status(),
                SecurityConfig.currentUser(authentication).principalKey()
        );
    }

    @PostMapping("/principals/roles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public RoleAssignment assignRole(
            @Valid @RequestBody RbacDtos.AssignRoleRequest request,
            Authentication authentication
    ) {
        return rbacService.assignRole(request, SecurityConfig.currentUser(authentication).principalKey());
    }

    @GetMapping("/principals/roles")
    @PreAuthorize("hasRole('ADMIN')")
    public List<RoleAssignment> listRoleAssignments(@RequestParam String principalKey) {
        return rbacService.listRoleAssignments(principalKey);
    }

    @DeleteMapping("/principals/roles")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void revokeRole(
            @RequestParam String principalKey,
            @RequestParam String scopeRoleKey,
            Authentication authentication
    ) {
        rbacService.revokeRole(principalKey, scopeRoleKey, SecurityConfig.currentUser(authentication).principalKey());
    }

    @GetMapping("/principals/audit")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AuthorizationAudit> listAuditEvents(@RequestParam String principalKey) {
        return rbacService.listAuditEvents(principalKey);
    }
}
