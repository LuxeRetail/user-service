package com.luxeretail.user;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
        String customerToken = fetchDevToken("cust-sub-1", List.of("CUSTOMER"));
        String adminToken = fetchDevToken("admin-sub-1", List.of("ADMIN"));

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

    private String fetchDevToken(String subject, List<String> roles) throws Exception {
        String payload = objectMapper.writeValueAsString(new TokenBody(subject, roles));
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
        String serviceToken = fetchDevToken("product-service", List.of("SERVICE"));
        mockMvc.perform(get("/api/users/employees/emp-1").header("Authorization", "Bearer " + serviceToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/users/employees").header("Authorization", "Bearer " + serviceToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/users/customers").header("Authorization", "Bearer " + serviceToken)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    private record TokenBody(String subject, List<String> roles) {
    }
}
