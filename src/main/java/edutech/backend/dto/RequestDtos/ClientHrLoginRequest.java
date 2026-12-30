package edutech.backend.dto.RequestDtos;

import lombok.Data;

@Data
public class ClientHrLoginRequest {
    private String email;
    private String clientCode;
    private String password;
}
