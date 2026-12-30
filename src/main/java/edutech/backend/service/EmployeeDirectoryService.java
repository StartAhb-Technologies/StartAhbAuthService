package edutech.backend.service;

import edutech.backend.Client.EmployeeClient;
import edutech.backend.dto.RequestDtos.DepartmentRequestDto;
import edutech.backend.dto.RequestDtos.EmployeeRegisterRequest;
import edutech.backend.dto.ResponseDtos.DepartmentResponseDto;
import edutech.backend.entity.Role;
import edutech.backend.entity.RoleName;
import edutech.backend.entity.User;
import edutech.backend.exception.CustomException;
import edutech.backend.repository.RoleRepository;
import edutech.backend.repository.UserRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.concurrent.ConcurrentHashMap;

import java.security.SecureRandom;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmployeeDirectoryService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final EmployeeClient employeeClient;

    private static final SecureRandom RANDOM = new SecureRandom();
    private final Map<String, Map<String, String>> credentialsStore = new ConcurrentHashMap<>();

    public List<Map<String, Object>> getActiveManagers() {
        List<User> managers = userRepository.findActiveUsersByRoles(
                List.of(RoleName.ROLE_MGR, RoleName.ROLE_ADMIN)
        );

        List<Map<String, Object>> result = new ArrayList<>();
        for (User u : managers) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", u.getId());
            item.put("firstName", u.getFirstName());
            item.put("lastName", u.getLastName());
            item.put("fullName", buildFullName(u));
            item.put("email", u.getEmail());

            boolean isAdmin = u.getRoles() != null && u.getRoles().stream()
                    .anyMatch(r -> r.getName() == RoleName.ROLE_ADMIN);
            item.put("designation", isAdmin ? "Admin" : "Manager");
            item.put("reportCount", userRepository.countByManagerId(u.getId()));
            result.add(item);
        }
        return result;
    }

    public Map<String, Object> getDirectorySummary() {
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("roleCounts", buildRoleCounts());

        List<User> recentUsers = userRepository.findTop10ByManagerIdIsNotNullOrderByCreatedAtDesc();
        Map<Long, String> managerNameCache = new HashMap<>();

        List<Map<String, Object>> recentAssignments = new ArrayList<>();
        for (User u : recentUsers) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("fullName", buildFullName(u));
            row.put("empCode", u.getEmpCode());
            row.put("role", mapUserRoleToUi(u));
            row.put("managerName", resolveManagerName(u.getManagerId(), managerNameCache));
            recentAssignments.add(row);
        }

        response.put("recentAssignments", recentAssignments);
        return response;
    }

    @Transactional
    public Map<String, Object> registerEmployee(EmployeeRegisterRequest request) {

        String empCode = safeTrim(request.getEmpCode());
        String firstName = safeTrim(request.getFirstName());
        String lastName = safeTrim(request.getLastName());
        String email = safeTrim(request.getEmail());
        String phone = safeTrim(request.getPhone());

        if (empCode == null || empCode.isBlank()) {
            throw new CustomException("Employee Code is required.", HttpStatus.BAD_REQUEST, "INVALID_EMP_CODE");
        }
        if (firstName == null || firstName.isBlank() || lastName == null || lastName.isBlank()) {
            throw new CustomException("First Name and Last Name are required.", HttpStatus.BAD_REQUEST, "INVALID_NAME");
        }
        if (email == null || email.isBlank()) {
            throw new CustomException("Work Email is required.", HttpStatus.BAD_REQUEST, "INVALID_EMAIL");
        }
        if (request.getManagerId() == null) {
            throw new CustomException("Reporting Manager is required.", HttpStatus.BAD_REQUEST, "MANAGER_REQUIRED");
        }

        if (userRepository.existsByEmpCode(empCode)) {
            throw new CustomException("Employee Code already exists: " + empCode, HttpStatus.CONFLICT, "DUPLICATE_EMP_CODE");
        }
        if (userRepository.existsByEmail(email)) {
            throw new CustomException("Work Email is already in use: " + email, HttpStatus.CONFLICT, "DUPLICATE_EMAIL");
        }
        if (phone != null && !phone.isBlank() && userRepository.existsByMobileNo(phone)) {
            throw new CustomException("Phone number is already in use: " + phone, HttpStatus.CONFLICT, "DUPLICATE_MOBILE");
        }

        RoleName targetRoleName = mapUiRoleToRoleName(request.getRole());
        Role assignedRole = roleRepository.findByName(targetRoleName)
                .orElseThrow(() -> new CustomException("Role not found in database: " + targetRoleName,
                        HttpStatus.INTERNAL_SERVER_ERROR, "ROLE_NOT_FOUND"));

        User manager = userRepository.findById(request.getManagerId())
                .orElseThrow(() -> new CustomException("Selected Reporting Manager not found.",
                        HttpStatus.BAD_REQUEST, "MANAGER_NOT_FOUND"));

        boolean validManagerRole = manager.getRoles() != null && manager.getRoles().stream()
                .anyMatch(r -> r.getName() == RoleName.ROLE_MGR || r.getName() == RoleName.ROLE_ADMIN);

        boolean activeManager = manager.getAccountStatus() == null || "ACTIVE".equalsIgnoreCase(manager.getAccountStatus());
        if (!validManagerRole || !activeManager) {
            throw new CustomException("Selected user is not an active Manager or Admin.",
                    HttpStatus.BAD_REQUEST, "INVALID_MANAGER");
        }

        String username = generateUniqueUsername(firstName, lastName);
        String tempPassword = generateTempPassword();
        String accountStatus = (request.getStatus() == null || request.getStatus().isBlank())
                ? "ACTIVE"
                : request.getStatus().trim().toUpperCase();

        User user = User.builder()
                .firstName(firstName)
                .lastName(lastName)
                .username(username)
                .email(email)
                .mobileNo(phone != null && !phone.isBlank() ? phone : null)
                .password(passwordEncoder.encode(tempPassword))
                .location(safeTrim(request.getWorkLocation()))
                .clientCode(generateUniqueClientCode())
                .empCode(empCode)
                .managerId(manager.getId())
                .accountStatus(accountStatus)
                .roles(Set.of(assignedRole))
                .build();

        User savedUser = userRepository.save(user);
        String fullName = buildFullName(savedUser);
        String managerName = buildFullName(manager);
        String uiRole = safeTrim(request.getRole()).toUpperCase();

        // Sync full HR profile to startahb-employee-service
        Map<String, Object> empPayload = new LinkedHashMap<>();
        empPayload.put("userId", savedUser.getId());
        empPayload.put("name", fullName);
        empPayload.put("email", email);
        empPayload.put("mobile", phone != null && !phone.isBlank() ? phone : null);
        empPayload.put("employeeId", empCode);
        empPayload.put("designation", safeTrim(request.getDesignation()));
        empPayload.put("departmentId", request.getDepartmentId());
        empPayload.put("joiningDate", safeTrim(request.getJoiningDate()));
        empPayload.put("accountStatus", accountStatus);
        empPayload.put("annualCtc", request.getAnnualCtc());
        empPayload.put("panNumber", safeTrim(request.getPanNumber()));
        empPayload.put("workLocation", safeTrim(request.getWorkLocation()));
        empPayload.put("managerId", manager.getId());
        empPayload.put("managerName", managerName);
        empPayload.put("role", uiRole);

        employeeClient.createEmployee(empPayload);

        // Send welcome credentials email
        String emailBody = String.format(
                "Hi %s,%n%nYour StartAhb Employee Portal account has been created.%n%n" +
                        "Employee Code: %s%nRole: %s%nReporting Manager: %s%nUsername: %s%nTemporary Password: %s%n%n" +
                        "Please log in using your email/username and change your password.%n",
                fullName, empCode, uiRole, managerName, username, tempPassword
        );
        emailService.sendSimpleMessage(email, "Welcome to StartAhb - Account Credentials", emailBody);

        //IntelliJ console log + tempPassword in response
        log.info("Employee registered -> email: {}, username: {}, tempPassword: {}", email, username, tempPassword);
        //to store auto generated username and password
        credentialsStore.put(empCode, Map.of(
                "empCode", empCode,
                "username", username,
                "tempPassword", tempPassword
        ));


        Map<String, Object> response = new LinkedHashMap<>();
        response.put("userId", savedUser.getId());
        response.put("empCode", empCode);
        response.put("username", username);
        response.put("tempPassword", tempPassword);
        response.put("fullName", fullName);
        response.put("role", uiRole);
        response.put("managerName", managerName);
        response.put("roleCounts", buildRoleCounts());
        return response;
    }

    private Map<String, Long> buildRoleCounts() {
        long employeeCount = userRepository.countByRoleName(RoleName.ROLE_EMP);
        long hrCount = userRepository.countByRoleName(RoleName.ROLE_HR);
        long managerCount = userRepository.countByRoleName(RoleName.ROLE_MGR);

        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("employee", employeeCount);
        counts.put("hr", hrCount);
        counts.put("manager", managerCount);
        counts.put("total", employeeCount + hrCount + managerCount);
        return counts;
    }

    private RoleName mapUiRoleToRoleName(String role) {
        if (role == null) {
            throw new CustomException("Portal Role is required.", HttpStatus.BAD_REQUEST, "ROLE_REQUIRED");
        }
        return switch (role.trim().toUpperCase()) {
            case "EMPLOYEE" -> RoleName.ROLE_EMP;
            case "HR" -> RoleName.ROLE_HR;
            case "MANAGER" -> RoleName.ROLE_MGR;
            default -> throw new CustomException("Invalid role selected: " + role, HttpStatus.BAD_REQUEST, "INVALID_ROLE");
        };
    }

    private String mapUserRoleToUi(User user) {
        if (user.getRoles() == null) return "EMPLOYEE";
        for (Role r : user.getRoles()) {
            if (r.getName() == RoleName.ROLE_HR) return "HR";
            if (r.getName() == RoleName.ROLE_MGR) return "MANAGER";
            if (r.getName() == RoleName.ROLE_EMP) return "EMPLOYEE";
        }
        return "EMPLOYEE";
    }

    private String resolveManagerName(Long managerId, Map<Long, String> cache) {
        if (managerId == null) return "Admin Direct";
        return cache.computeIfAbsent(managerId, id ->
                userRepository.findById(id)
                        .map(this::buildFullName)
                        .orElse("Admin Direct")
        );
    }

    private String buildFullName(User user) {
        String first = user.getFirstName() != null ? user.getFirstName().trim() : "";
        String last = user.getLastName() != null ? user.getLastName().trim() : "";
        return (first + " " + last).trim();
    }

    private String generateUniqueUsername(String firstName, String lastName) {
        String base = (firstName + lastName).toLowerCase().replaceAll("[^a-z0-9]", "");
        if (base.isEmpty()) base = "emp";
        String candidate = base;
        int suffix = 1;
        while (userRepository.existsByUsername(candidate)) {
            candidate = base + suffix++;
        }
        return candidate;
    }

    private String generateUniqueClientCode() {
        String code;
        do {
            code = String.valueOf(100000 + RANDOM.nextInt(900000));
        } while (userRepository.existsByClientCode(code));
        return code;
    }

    private String generateTempPassword() {
        return "StartAhb@" + (1000 + RANDOM.nextInt(9000));
    }

    private String safeTrim(String val) {
        return val != null ? val.trim() : null;
    }

    //fetch Credentials
    public Map<String, String> getStoredCredentials(String empCode) {
        Map<String, String> creds = credentialsStore.get(empCode);
        if (creds == null) {
            throw new CustomException("Credentials not found for: " + empCode,
                    HttpStatus.NOT_FOUND, "CREDENTIALS_NOT_FOUND");
        }
        return creds;
    }



    public DepartmentResponseDto createDepartment(DepartmentRequestDto request) {
        String cleanName = request != null ? safeTrim(request.getName()) : null;

        if (cleanName == null || cleanName.isBlank()) {
            throw new CustomException("Department name is required.", HttpStatus.BAD_REQUEST, "INVALID_DEPARTMENT");
        }

        request.setName(cleanName);
        try {
            return employeeClient.createDepartment(request);
        } catch (feign.FeignException.Conflict ex) {
            throw new CustomException("Department already exists: " + cleanName,
                    HttpStatus.CONFLICT, "DUPLICATE_DEPARTMENT");
        }
    }

    public List<DepartmentResponseDto> getAllDepartments() {
        return employeeClient.getAllDepartments();
    }

    public DepartmentResponseDto getDepartmentById(Long id) {
        if (id == null || id <= 0) {
            throw new CustomException("Valid departmentId is required.",
                    HttpStatus.BAD_REQUEST, "INVALID_DEPARTMENT_ID");
        }
        try {
            return employeeClient.getDepartmentById(id);
        } catch (FeignException.NotFound ex) {
            throw new CustomException("Department not found with id: " + id,
                    HttpStatus.NOT_FOUND, "DEPARTMENT_NOT_FOUND");
        }
    }

}