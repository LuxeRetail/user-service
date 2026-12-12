package com.luxeretail.user.rbac;

import com.luxeretail.user.common.ApiException;
import com.luxeretail.user.common.IdGenerator;
import com.luxeretail.user.customer.Customer;
import com.luxeretail.user.customer.CustomerDtos;
import com.luxeretail.user.customer.CustomerService;
import com.luxeretail.user.employee.Employee;
import com.luxeretail.user.employee.EmployeeService;
import com.luxeretail.user.security.SecurityConfig.CurrentUser;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class RbacService {

    private final RbacRepository rbacRepository;
    private final CustomerService customerService;
    private final EmployeeService employeeService;

    public RbacService(
            RbacRepository rbacRepository,
            CustomerService customerService,
            EmployeeService employeeService
    ) {
        this.rbacRepository = rbacRepository;
        this.customerService = customerService;
        this.employeeService = employeeService;
    }

    public Role createRole(RbacDtos.CreateRoleRequest req) {
        String roleCode = req.roleCode().trim().toUpperCase();
        rbacRepository.findRole(roleCode).ifPresent(existing -> {
            throw ApiException.conflict("Role already exists: " + roleCode);
        });

        String now = IdGenerator.nowIso();
        Role role = new Role();
        role.setRoleCode(roleCode);
        role.setName(req.name().trim());
        role.setDescription(req.description());
        role.setStatus("ACTIVE");
        role.setCreatedAt(now);
        role.setUpdatedAt(now);
        return rbacRepository.saveRole(role);
    }

    public List<Role> listRoles() {
        return rbacRepository.findAllRoles();
    }

    public RbacDtos.RoleWithPermissions getRoleWithPermissions(String roleCode) {
        String normalized = roleCode.trim().toUpperCase();
        Role role = rbacRepository.findRole(normalized)
                .orElseThrow(() -> ApiException.notFound("Role not found: " + normalized));
        List<String> permissions = rbacRepository.findPermissionsByRole(normalized).stream()
                .map(RolePermission::getPermissionCode)
                .toList();
        return new RbacDtos.RoleWithPermissions(role, permissions);
    }

    public RolePermission addPermission(String roleCode, String permissionCode) {
        String normalizedRole = roleCode.trim().toUpperCase();
        rbacRepository.findRole(normalizedRole)
                .orElseThrow(() -> ApiException.notFound("Role not found: " + normalizedRole));

        RolePermission rp = new RolePermission();
        rp.setRoleCode(normalizedRole);
        rp.setPermissionCode(permissionCode.trim().toLowerCase());
        rp.setCreatedAt(IdGenerator.nowIso());
        return rbacRepository.savePermission(rp);
    }

    public void removePermission(String roleCode, String permissionCode) {
        rbacRepository.deletePermission(roleCode.trim().toUpperCase(), permissionCode.trim().toLowerCase());
    }

    public AuthPrincipal linkPrincipal(RbacDtos.LinkPrincipalRequest req, String actorPrincipalKey) {
        String profileType = req.profileType().trim().toUpperCase();
        if ("CUSTOMER".equals(profileType)) {
            customerService.getCustomer(req.profileId());
        } else if ("EMPLOYEE".equals(profileType)) {
            employeeService.getEmployee(req.profileId());
        } else {
            throw ApiException.badRequest("profileType must be CUSTOMER or EMPLOYEE");
        }

        String issuer = req.issuer().trim();
        String subject = req.subject().trim();
        String principalKey = issuer + "#" + subject;

        rbacRepository.findPrincipal(principalKey).ifPresent(existing -> {
            throw ApiException.conflict("Principal already linked: " + principalKey);
        });

        String now = IdGenerator.nowIso();
        AuthPrincipal principal = new AuthPrincipal();
        principal.setPrincipalKey(principalKey);
        principal.setIssuer(issuer);
        principal.setSubject(subject);
        principal.setProfileType(profileType);
        principal.setProfileId(req.profileId().trim());
        principal.setStatus("ACTIVE");
        principal.setCreatedAt(now);
        principal.setUpdatedAt(now);
        rbacRepository.savePrincipalWithAudit(principal,
                audit(principalKey, actorPrincipalKey, "PRINCIPAL_LINKED", null, req.profileId()), true);
        return principal;
    }

    public AuthPrincipal getPrincipal(String principalKey) {
        return rbacRepository.findPrincipal(principalKey)
                .orElseThrow(() -> ApiException.notFound("Principal not found: " + principalKey));
    }

    public List<AuthPrincipal> findPrincipalsByProfileId(String profileId) {
        return rbacRepository.findPrincipalsByProfileId(profileId);
    }

    public AuthPrincipal updatePrincipalStatus(String principalKey, String status, String actorPrincipalKey) {
        AuthPrincipal principal = getPrincipal(principalKey);
        principal.setStatus(status.trim().toUpperCase());
        principal.setUpdatedAt(IdGenerator.nowIso());
        rbacRepository.savePrincipalWithAudit(principal,
                audit(principalKey, actorPrincipalKey, "PRINCIPAL_STATUS_UPDATED", null, principal.getStatus()), false);
        return principal;
    }

    public RoleAssignment assignRole(RbacDtos.AssignRoleRequest req, String actorPrincipalKey) {
        if (req.expiresAt() != null && !req.expiresAt().isBlank()) {
            try { Instant.parse(req.expiresAt()); }
            catch (java.time.format.DateTimeParseException invalid) { throw ApiException.badRequest("expiresAt must be an ISO instant"); }
        }
        getPrincipal(req.principalKey());
        String roleCode = req.roleCode().trim().toUpperCase();
        rbacRepository.findRole(roleCode)
                .orElseThrow(() -> ApiException.notFound("Role not found: " + roleCode));

        String scopeType = (req.scopeType() == null || req.scopeType().isBlank())
                ? "GLOBAL" : req.scopeType().trim().toUpperCase();
        String scopeId = (req.scopeId() == null || req.scopeId().isBlank())
                ? "*" : req.scopeId().trim();
        String scopeRoleKey = scopeType + "#" + scopeId + "#" + roleCode;

        RoleAssignment assignment = new RoleAssignment();
        assignment.setPrincipalKey(req.principalKey());
        assignment.setScopeRoleKey(scopeRoleKey);
        assignment.setRoleCode(roleCode);
        assignment.setScopeType(scopeType);
        assignment.setScopeId(scopeId);
        assignment.setAssignedBy(actorPrincipalKey);
        assignment.setAssignedAt(IdGenerator.nowIso());
        assignment.setExpiresAt(req.expiresAt());
        rbacRepository.saveAssignmentWithAudit(assignment,
                audit(req.principalKey(), actorPrincipalKey, "ROLE_ASSIGNED", roleCode, scopeId));
        return assignment;
    }

    public void revokeRole(String principalKey, String scopeRoleKey, String actorPrincipalKey) {
        RoleAssignment existing = rbacRepository.findAssignment(principalKey, scopeRoleKey)
                .orElseThrow(() -> ApiException.notFound(
                        "Role assignment not found: " + scopeRoleKey + " for principal: " + principalKey));
        rbacRepository.deleteAssignmentWithAudit(principalKey, scopeRoleKey,
                audit(principalKey, actorPrincipalKey, "ROLE_REVOKED", existing.getRoleCode(), existing.getScopeId()));
    }

    public List<RoleAssignment> listRoleAssignments(String principalKey) {
        return rbacRepository.findAssignmentsByPrincipal(principalKey);
    }

    public List<AuthorizationAudit> listAuditEvents(String principalKey) {
        return rbacRepository.findAuditsByPrincipal(principalKey);
    }

    public RbacDtos.MeResponse resolveMe(CurrentUser current) {
        AuthPrincipal principal = rbacRepository.findPrincipal(current.principalKey()).orElse(null);

        Customer customerProfile = null;
        Employee employeeProfile = null;
        if (principal != null) {
            if ("CUSTOMER".equalsIgnoreCase(principal.getProfileType())) {
                customerProfile = customerService.getCustomer(principal.getProfileId());
            } else if ("EMPLOYEE".equalsIgnoreCase(principal.getProfileType())) {
                employeeProfile = employeeService.getEmployee(principal.getProfileId());
            }
        }

        List<RoleAssignment> activeAssignments = rbacRepository.findAssignmentsByPrincipal(current.principalKey())
                .stream()
                .filter(this::isNotExpired)
                .toList();

        Set<String> permissions = new LinkedHashSet<>();
        for (RoleAssignment assignment : activeAssignments) {
            rbacRepository.findPermissionsByRole(assignment.getRoleCode())
                    .forEach(rp -> permissions.add(rp.getPermissionCode()));
        }

        return new RbacDtos.MeResponse(
                current.principalKey(),
                current.issuer(),
                current.subject(),
                current.email(),
                current.roles(),
                principal,
                customerProfile,
                employeeProfile,
                activeAssignments,
                permissions
        );
    }

    public RbacDtos.MeResponse onboardCurrentCustomer(
            CurrentUser current,
            CustomerDtos.CreateCustomerRequest req
    ) {
        if (rbacRepository.findPrincipal(current.principalKey()).isPresent()) {
            throw ApiException.conflict("Current principal is already linked to a profile");
        }

        Customer customer = customerService.prepareCustomer(req);
        var principal = new AuthPrincipal();
        principal.setPrincipalKey(current.principalKey()); principal.setIssuer(current.issuer());
        principal.setSubject(current.subject()); principal.setProfileType("CUSTOMER");
        principal.setProfileId(customer.getCustomerId()); principal.setStatus("ACTIVE");
        principal.setCreatedAt(IdGenerator.nowIso()); principal.setUpdatedAt(principal.getCreatedAt());
        RoleAssignment assignment = null;
        if (rbacRepository.findRole("CUSTOMER").isPresent()) {
            assignment = new RoleAssignment(); assignment.setPrincipalKey(current.principalKey());
            assignment.setRoleCode("CUSTOMER"); assignment.setScopeRoleKey("GLOBAL#*#CUSTOMER");
            assignment.setScopeType("GLOBAL"); assignment.setScopeId("*");
            assignment.setAssignedBy(current.principalKey()); assignment.setAssignedAt(principal.getCreatedAt());
        }
        rbacRepository.onboard(customer, principal, assignment,
                audit(current.principalKey(), current.principalKey(), "CUSTOMER_ONBOARDED", "CUSTOMER", customer.getCustomerId()));
        return resolveMe(current);
    }

    private boolean isNotExpired(RoleAssignment assignment) {
        if (assignment.getExpiresAt() == null || assignment.getExpiresAt().isBlank()) {
            return true;
        }
        try {
            return Instant.parse(assignment.getExpiresAt()).isAfter(Instant.now());
        } catch (Exception ignored) {
            return false;
        }
    }

    private AuthorizationAudit audit(
            String principalKey,
            String actorPrincipalKey,
            String action,
            String roleCode,
            String scopeId
    ) {
        String now = IdGenerator.nowIso();
        AuthorizationAudit audit = new AuthorizationAudit();
        audit.setPrincipalKey(principalKey);
        audit.setTimestampEventKey(now + "#" + IdGenerator.nextId("evt"));
        audit.setActorPrincipalKey(actorPrincipalKey);
        audit.setAction(action);
        audit.setRoleCode(roleCode);
        audit.setScopeId(scopeId);
        audit.setOccurredAt(now);
        return audit;
    }
}
