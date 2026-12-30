package edutech.backend.dto.RequestDtos;

import lombok.Data;

@Data
public class EmployeeRegisterRequest {

    private String empCode;
    private String firstName;
    private String lastName;
    private String fullName;
    private String email;
    private String phone;
    private String joiningDate;
    private String status;
    private String role;         // "EMPLOYEE", "HR", "MANAGER"
    private Long managerId;
    private Long departmentId;
    private String designation;
    private Double annualCtc;
    private String panNumber;
    private String workLocation;

}
