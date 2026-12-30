package edutech.backend.dto.RequestDtos;

import lombok.Data;

@Data
public class GenerateTokenRequest {

      private String email;

    private Long userId;

    private String role;

}