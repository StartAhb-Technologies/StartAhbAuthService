package edutech.backend.Client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

@FeignClient(name = "startahb-employee-service")
public interface EmployeeClient {

    @PostMapping("/api/v1/employees")
    void createEmployee(@RequestBody Map<String, Object> request);
}
