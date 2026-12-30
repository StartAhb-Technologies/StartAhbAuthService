package edutech.backend.controller;

import edutech.backend.dto.ApiResponse;
import edutech.backend.dto.RequestDtos.DepartmentRequestDto;
import edutech.backend.dto.RequestDtos.EmployeeRegisterRequest;
import edutech.backend.dto.ResponseDtos.DepartmentResponseDto;
import edutech.backend.service.EmployeeDirectoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/employee-directory")
@RequiredArgsConstructor
public class EmployeeDirectoryController {

    private final EmployeeDirectoryService employeeDirectoryService;

    @GetMapping("/managers")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MGR')")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getActiveManagers() {
        List<Map<String, Object>> managers = employeeDirectoryService.getActiveManagers();
        return ResponseEntity.ok(ApiResponse.success("Active managers fetched successfully", managers, HttpStatus.OK.value()));
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MGR')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getSummary() {
        Map<String, Object> summary = employeeDirectoryService.getDirectorySummary();
        return ResponseEntity.ok(ApiResponse.success("Directory summary fetched successfully", summary, HttpStatus.OK.value()));
    }

    @PostMapping("/employees")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> registerEmployee(@RequestBody EmployeeRegisterRequest request) {
        Map<String, Object> result = employeeDirectoryService.registerEmployee(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Employee registered successfully", result, HttpStatus.CREATED.value()));
    }

    @GetMapping("/credentials/{empCode}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, String>>> getCredentials(
            @PathVariable String empCode) {
        return ResponseEntity.ok(ApiResponse.success(
                "Credentials fetched successfully",
                employeeDirectoryService.getStoredCredentials(empCode),
                HttpStatus.OK.value()
        ));
    }


    @PostMapping("/department/create")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<DepartmentResponseDto>> createDepartment(
            @Valid @RequestBody DepartmentRequestDto request) {
        DepartmentResponseDto created = employeeDirectoryService.createDepartment(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Department created successfully", created, HttpStatus.CREATED.value()));
    }

    @GetMapping("/departments/getAll")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MGR')")
    public ResponseEntity<ApiResponse<List<DepartmentResponseDto>>> getAllDepartments() {
        List<DepartmentResponseDto> departments = employeeDirectoryService.getAllDepartments();
        return ResponseEntity.ok(ApiResponse.success("Departments fetched successfully", departments, HttpStatus.OK.value()));
    }

    @GetMapping("/department/get/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MGR')")
    public ResponseEntity<ApiResponse<DepartmentResponseDto>> getDepartmentById(@PathVariable Long id) {
        DepartmentResponseDto department = employeeDirectoryService.getDepartmentById(id);
        return ResponseEntity.ok(ApiResponse.success("Department fetched successfully", department, HttpStatus.OK.value()));
    }
}