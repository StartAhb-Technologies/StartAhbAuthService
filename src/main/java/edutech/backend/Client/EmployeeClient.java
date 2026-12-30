package edutech.backend.Client;

import edutech.backend.dto.RequestDtos.DepartmentRequestDto;
import edutech.backend.dto.ResponseDtos.DepartmentResponseDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;
import java.util.Map;

@FeignClient(name = "startahb-employee-service")
public interface EmployeeClient {

    @PostMapping("/api/v1/employees")
    void createEmployee(@RequestBody Map<String, Object> request);

    @PostMapping("/api/departments")
    DepartmentResponseDto createDepartment(@RequestBody DepartmentRequestDto request);

    @GetMapping("/api/departments")
    List<DepartmentResponseDto> getAllDepartments();

    @GetMapping("/api/departments/{id}")
    DepartmentResponseDto getDepartmentById(@PathVariable("id") Long id);


//    @PostMapping("/api/departments")
//    Map<String, Object> createDepartment(@RequestBody Map<String, Object> request);
//
//    @GetMapping("/api/departments")
//    List<Map<String, Object>> getAllDepartments();
//
//    @GetMapping("/api/departments/{id}")
//    Map<String, Object> getDepartmentById(@PathVariable("id") Long id);
}
