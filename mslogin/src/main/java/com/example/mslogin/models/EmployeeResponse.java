package com.example.mslogin.models;

import com.example.mslogin.login.entity.Employee;
import com.example.mslogin.login.entity.Role;

/**
 * Public representation of an employee. Never includes the password hash.
 */
public class EmployeeResponse {
    private Long id;
    private String name;
    private String email;
    private RoleModel role;

    public static EmployeeResponse from(Employee employee) {
        EmployeeResponse response = new EmployeeResponse();
        response.id = employee.getId();
        response.name = employee.getName();
        response.email = employee.getEmail();
        Role role = employee.getRole();
        if (role != null) {
            RoleModel roleModel = new RoleModel();
            roleModel.setId(role.getId());
            roleModel.setName(role.getName());
            response.role = roleModel;
        }
        return response;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public RoleModel getRole() {
        return role;
    }
}
