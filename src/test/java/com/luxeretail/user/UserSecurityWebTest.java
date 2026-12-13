package com.luxeretail.user;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.luxeretail.user.customer.Customer;
import com.luxeretail.user.customer.CustomerService;
import com.luxeretail.user.employee.EmployeeService;
import com.luxeretail.user.rbac.RbacDtos;
import com.luxeretail.user.rbac.RbacService;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = {
        "app.dynamodb.auto-create-tables=false",
        "app.dynamodb.seed-default-roles=false",
        "app.security.mode=local"
})
@AutoConfigureMockMvc
class UserSecurityWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private RbacService rbacService;

    @MockitoBean
    private EmployeeService employeeService;

    @MockitoBean
    private CustomerService customerService;

    @MockitoBean
    private com.luxeretail.user.rbac.RbacRepository rbacRepository;

    @Test
    void customerCannotReadOrChangeAnotherCustomersData() throws Exception {
        String token = fetchDevToken("owner", List.of("CUSTOMER"), null);
        var link = new com.luxeretail.user.rbac.AuthPrincipal();
        link.setStatus("ACTIVE");
        link.setProfileType("CUSTOMER");
        link.setProfileId("cust_own");
        when(rbacRepository.findPrincipal("https://local.luxeretail.dev#owner"))
                .thenReturn(java.util.Optional.of(link));
        mockMvc.perform(get("/api/users/customers/cust_other").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/users/customers/cust_other").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"firstName\":\"Changed\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users/customers/cust_own").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        link.setStatus("INACTIVE");
        mockMvc.perform(get("/api/users/customers/cust_own").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void healthEndpoint_isPublic() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }

    @Test
    void meEndpoint_requiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void devToken_worksForCustomerAndEnforcesAdminOnEmployees() throws Exception {
        String customerToken = fetchDevToken("cust-sub-1", List.of("CUSTOMER"), null);
        String adminToken = fetchDevToken("admin-sub-1", List.of("ADMIN"), null);

        when(rbacService.resolveMe(any())).thenReturn(new RbacDtos.MeResponse(
                "https://local.luxeretail.dev#cust-sub-1",
                "https://local.luxeretail.dev",
                "cust-sub-1",
                "cust-sub-1@luxeretail.local",
                Set.of("CUSTOMER"),
                null,
                null,
                null,
                List.of(),
                Set.of()
        ));
        when(employeeService.listEmployees()).thenReturn(List.of());

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subject").value("cust-sub-1"));

        mockMvc.perform(get("/api/users/employees")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users/employees")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    void m2mToken_canOnlyReadCustomerAndAddresses() throws Exception {
        String m2mToken = fetchDevToken(
                "notification-service",
                null,
                List.of("luxeretail-users/customers.read")
        );

        Customer customer = new Customer();
        customer.setCustomerId("cust_123");
        customer.setContactEmail("alice@example.com");
        customer.setLocale("en-US");
        when(customerService.getCustomer("cust_123")).thenReturn(customer);

        mockMvc.perform(get("/api/users/customers/cust_123")
                        .header("Authorization", "Bearer " + m2mToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contactEmail").value("alice@example.com"));

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + m2mToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/users/customers/cust_123")
                        .header("Authorization", "Bearer " + m2mToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstName\":\"Blocked\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users/employees")
                        .header("Authorization", "Bearer " + m2mToken))
                .andExpect(status().isForbidden());
    }

    private String fetchDevToken(String subject, List<String> roles, List<String> scopes) throws Exception {
        String payload = objectMapper.writeValueAsString(new TokenBody(subject, roles, scopes));
        MvcResult result = mockMvc.perform(post("/api/users/auth/dev-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }

    @Test
    void serviceIdentityCanReadEmployeeButCannotListOrWrite() throws Exception {
        String serviceToken = fetchDevToken("product-service", List.of("SERVICE"), null);
        mockMvc.perform(get("/api/users/me").header("Authorization", "Bearer " + serviceToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users/employees/emp-1").header("Authorization", "Bearer " + serviceToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/users/employees").header("Authorization", "Bearer " + serviceToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/users/customers").header("Authorization", "Bearer " + serviceToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void employeeReadScopeCannotReadCustomersOrMutateEmployees() throws Exception {
        String token = fetchDevToken("product-service", null, List.of("luxeretail-users/employees.read"));
        mockMvc.perform(get("/api/users/employees/emp-1").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/users/customers/cust-1").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/users/employees/emp-1").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users/employees").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    private record TokenBody(String subject, List<String> roles, List<String> scopes) {
    }
}
