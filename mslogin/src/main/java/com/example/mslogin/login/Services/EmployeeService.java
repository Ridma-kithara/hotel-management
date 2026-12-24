package com.example.mslogin.login.Services;

import com.example.mslogin.login.entity.Employee;
import com.example.mslogin.login.entity.Role;
import com.example.mslogin.login.repository.EmployeeRepository;
import com.example.mslogin.login.repository.RoleRepository;
import com.example.mslogin.models.EmployeeResponse;
import com.example.mslogin.models.RegisterRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;

@Service
public class EmployeeService {
    private final EmployeeRepository employeeRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public EmployeeService(EmployeeRepository employeeRepository,
                           RoleRepository roleRepository,
                           PasswordEncoder passwordEncoder) {
        this.employeeRepository = employeeRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<EmployeeResponse> getAllEmployees() {
        return employeeRepository.findAll().stream().map(EmployeeResponse::from).toList();
    }

    public EmployeeResponse register(RegisterRequest request) {
        if (request == null) {
            throw badRequest("Request body is required.");
        }
        String name = trimToNull(request.getName());
        String email = trimToNull(request.getEmail());
        String password = request.getPassword();
        if (name == null || email == null || password == null || password.isBlank()) {
            throw badRequest("Name, email and password are required.");
        }
        if (password.length() < 8) {
            throw badRequest("Password must be at least 8 characters.");
        }
        String normalizedEmail = email.toLowerCase(Locale.ROOT);
        if (employeeRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }

        Employee employee = new Employee();
        employee.setName(name);
        employee.setEmail(normalizedEmail);
        employee.setPassword(passwordEncoder.encode(password));
        employee.setRole(resolveRole(request));
        return EmployeeResponse.from(employeeRepository.save(employee));
    }

    private Role resolveRole(RegisterRequest request) {
        if (request.getRoleId() != null) {
            return roleRepository.findById(request.getRoleId())
                    .orElseThrow(() -> badRequest("Unknown roleId."));
        }
        String roleName = trimToNull(request.getRoleName());
        if (roleName != null) {
            return roleRepository.findByNameIgnoreCase(roleName)
                    .orElseThrow(() -> badRequest("Unknown roleName."));
        }
        throw badRequest("roleId or roleName is required.");
    }

    /**
     * Checks credentials. Returns the employee when valid, otherwise throws 401.
     * Legacy plaintext rows still in older databases are upgraded to BCrypt on
     * the first successful login.
     */
    public Employee authenticate(String email, String rawPassword) {
        if (email == null || email.isBlank() || rawPassword == null || rawPassword.isEmpty()) {
            throw unauthorized();
        }
        Employee employee = employeeRepository
                .findByEmailIgnoreCase(email.trim().toLowerCase(Locale.ROOT))
                .orElse(null);
        if (employee == null || employee.getPassword() == null) {
            throw unauthorized();
        }
        String stored = employee.getPassword();
        if (isBcryptHash(stored)) {
            if (!passwordEncoder.matches(rawPassword, stored)) {
                throw unauthorized();
            }
        } else {
            // Migration path for rows created before password hashing was added.
            boolean matches = MessageDigest.isEqual(
                    stored.getBytes(StandardCharsets.UTF_8),
                    rawPassword.getBytes(StandardCharsets.UTF_8));
            if (!matches) {
                throw unauthorized();
            }
            employee.setPassword(passwordEncoder.encode(rawPassword));
            employeeRepository.save(employee);
        }
        return employee;
    }

    public Employee getEmployeeByEmail(String email) {
        if (email == null) {
            return null;
        }
        return employeeRepository.findByEmailIgnoreCase(email.trim().toLowerCase(Locale.ROOT)).orElse(null);
    }

    public void deleteEmployee(Long id) {
        if (!employeeRepository.existsById(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found");
        }
        employeeRepository.deleteById(id);
    }

    private static boolean isBcryptHash(String value) {
        return value.startsWith("$2a$") || value.startsWith("$2b$") || value.startsWith("$2y$");
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static ResponseStatusException badRequest(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
    }

    private static ResponseStatusException unauthorized() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
    }
}
