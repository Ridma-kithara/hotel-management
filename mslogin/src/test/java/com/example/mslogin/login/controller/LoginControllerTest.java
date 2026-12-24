package com.example.mslogin.login.controller;

import com.example.mslogin.login.Services.EmployeeService;
import com.example.mslogin.login.entity.Employee;
import com.example.mslogin.login.entity.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LoginControllerTest {

    private EmployeeService employeeService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        employeeService = mock(EmployeeService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new LoginController(employeeService)).build();
    }

    @Test
    void loginReturnsPublicEmployeeWithoutPassword() throws Exception {
        Role role = new Role();
        role.setId(1L);
        role.setName("Admin");
        Employee employee = new Employee();
        employee.setId(7L);
        employee.setName("Jane Doe");
        employee.setEmail("jane@example.com");
        employee.setPassword("$2a$10$hash-must-never-leave-the-server");
        employee.setRole(role);
        when(employeeService.authenticate("jane@example.com", "s3cret-pass")).thenReturn(employee);

        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"jane@example.com\",\"password\":\"s3cret-pass\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.name").value("Jane Doe"))
                .andExpect(jsonPath("$.email").value("jane@example.com"))
                .andExpect(jsonPath("$.role.name").value("Admin"))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    @Test
    void loginReturns401ForInvalidCredentials() throws Exception {
        when(employeeService.authenticate(any(), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"jane@example.com\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.password").doesNotExist());
    }
}
