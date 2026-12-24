package com.example.mslogin.login.controller;

import com.example.mslogin.login.repository.RoleRepository;
import com.example.mslogin.models.RoleModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/roles")
public class RoleController {
    private final RoleRepository roleRepository;

    public RoleController(RoleRepository roleRepository) {
        this.roleRepository = roleRepository;
    }

    @GetMapping
    public List<RoleModel> getAllRoles() {
        return roleRepository.findAll().stream().map(role -> {
            RoleModel model = new RoleModel();
            model.setId(role.getId());
            model.setName(role.getName());
            return model;
        }).toList();
    }
}
