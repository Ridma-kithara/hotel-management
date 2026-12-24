package com.example.mslogin.login.Services;

import com.example.mslogin.login.entity.Employee;
import com.example.mslogin.login.entity.Role;
import com.example.mslogin.login.repository.EmployeeRepository;
import com.example.mslogin.login.repository.RoleRepository;
import com.example.mslogin.models.EmployeeResponse;
import com.example.mslogin.models.RegisterRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmployeeServiceTest {

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private RoleRepository roleRepository;

    private PasswordEncoder passwordEncoder;
    private EmployeeService employeeService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        employeeService = new EmployeeService(employeeRepository, roleRepository, passwordEncoder);
    }

    private static Role role(long id, String name) {
        Role role = new Role();
        role.setId(id);
        role.setName(name);
        return role;
    }

    @Test
    void registerHashesPasswordAndReturnsPublicView() {
        Role staff = role(2L, "Staff");
        when(employeeRepository.existsByEmailIgnoreCase("jane@example.com")).thenReturn(false);
        when(roleRepository.findByNameIgnoreCase("staff")).thenReturn(Optional.of(staff));
        when(employeeRepository.save(any(Employee.class))).thenAnswer(invocation -> {
            Employee saved = invocation.getArgument(0);
            saved.setId(10L);
            return saved;
        });

        RegisterRequest request = new RegisterRequest();
        request.setName("  Jane Doe  ");
        request.setEmail(" Jane@Example.com ");
        request.setPassword("s3cret-pass");
        request.setRoleName("staff");

        EmployeeResponse response = employeeService.register(request);

        ArgumentCaptor<Employee> captor = ArgumentCaptor.forClass(Employee.class);
        verify(employeeRepository).save(captor.capture());
        Employee saved = captor.getValue();
        assertEquals("Jane Doe", saved.getName());
        assertEquals("jane@example.com", saved.getEmail());
        assertNotNull(saved.getPassword());
        assertTrue(saved.getPassword().startsWith("$2"), "password should be stored as a BCrypt hash");
        assertTrue(passwordEncoder.matches("s3cret-pass", saved.getPassword()));
        assertEquals(staff, saved.getRole());

        assertEquals(10L, response.getId());
        assertEquals("jane@example.com", response.getEmail());
        assertEquals("Staff", response.getRole().getName());
    }

    @Test
    void registerRejectsDuplicateEmail() {
        when(employeeRepository.existsByEmailIgnoreCase("taken@example.com")).thenReturn(true);
        RegisterRequest request = new RegisterRequest();
        request.setName("Taken");
        request.setEmail("taken@example.com");
        request.setPassword("password123");
        request.setRoleId(1L);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> employeeService.register(request));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void registerRejectsUnknownRole() {
        when(employeeRepository.existsByEmailIgnoreCase("new@example.com")).thenReturn(false);
        when(roleRepository.findById(99L)).thenReturn(Optional.empty());
        RegisterRequest request = new RegisterRequest();
        request.setName("New User");
        request.setEmail("new@example.com");
        request.setPassword("password123");
        request.setRoleId(99L);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> employeeService.register(request));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void registerRejectsShortPassword() {
        RegisterRequest request = new RegisterRequest();
        request.setName("Short Pass");
        request.setEmail("short@example.com");
        request.setPassword("1234567");
        request.setRoleId(1L);

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> employeeService.register(request));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void authenticateAcceptsBcryptPasswordIgnoringEmailCase() {
        Employee employee = new Employee();
        employee.setId(1L);
        employee.setEmail("jane@example.com");
        employee.setPassword(passwordEncoder.encode("s3cret-pass"));
        when(employeeRepository.findByEmailIgnoreCase("jane@example.com")).thenReturn(Optional.of(employee));

        Employee result = employeeService.authenticate(" JANE@example.com ", "s3cret-pass");

        assertEquals(1L, result.getId());
        verify(employeeRepository, never()).save(any());
    }

    @Test
    void authenticateRejectsWrongPasswordWithUnauthorized() {
        Employee employee = new Employee();
        employee.setPassword(passwordEncoder.encode("right-password"));
        when(employeeRepository.findByEmailIgnoreCase("jane@example.com")).thenReturn(Optional.of(employee));

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> employeeService.authenticate("jane@example.com", "wrong-password"));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    }

    @Test
    void authenticateRejectsUnknownEmailWithUnauthorized() {
        when(employeeRepository.findByEmailIgnoreCase("nobody@example.com")).thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> employeeService.authenticate("nobody@example.com", "whatever"));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    }

    @Test
    void authenticateUpgradesLegacyPlaintextPasswordOnSuccess() {
        Employee employee = new Employee();
        employee.setId(5L);
        employee.setEmail("legacy@example.com");
        employee.setPassword("old-plaintext");
        when(employeeRepository.findByEmailIgnoreCase("legacy@example.com")).thenReturn(Optional.of(employee));

        employeeService.authenticate("legacy@example.com", "old-plaintext");

        assertTrue(employee.getPassword().startsWith("$2"), "legacy password should be re-hashed");
        assertTrue(passwordEncoder.matches("old-plaintext", employee.getPassword()));
        verify(employeeRepository).save(employee);
    }

    @Test
    void authenticateDoesNotUpgradeWhenLegacyPasswordIsWrong() {
        Employee employee = new Employee();
        employee.setPassword("old-plaintext");
        when(employeeRepository.findByEmailIgnoreCase("legacy@example.com")).thenReturn(Optional.of(employee));

        assertThrows(ResponseStatusException.class,
                () -> employeeService.authenticate("legacy@example.com", "not-the-password"));
        assertEquals("old-plaintext", employee.getPassword());
        verify(employeeRepository, never()).save(any());
    }
}
