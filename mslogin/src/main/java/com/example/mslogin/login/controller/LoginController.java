package com.example.mslogin.login.controller;

import com.example.mslogin.login.Services.EmployeeService;
import com.example.mslogin.login.entity.Employee;
import com.example.mslogin.models.EmployeeResponse;
import com.example.mslogin.models.LoginRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/login")
public class LoginController {
    private final EmployeeService employeeService;

    public LoginController(EmployeeService employeeService) {
        this.employeeService = employeeService;
    }

    /**
     * Validates email + password. Returns 200 with the public employee view,
     * 401 for invalid credentials, or 400 for a missing body.
     */
    @PostMapping
    public ResponseEntity<EmployeeResponse> login(@RequestBody LoginRequest loginRequest) {
        if (loginRequest == null) {
            return ResponseEntity.badRequest().build();
        }
        Employee employee = employeeService.authenticate(loginRequest.getEmail(), loginRequest.getPassword());
        return ResponseEntity.ok(EmployeeResponse.from(employee));
    }
}
