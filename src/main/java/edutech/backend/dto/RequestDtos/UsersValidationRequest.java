package edutech.backend.dto.RequestDtos;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class UsersValidationRequest {

    private List<Long> userIds;

}
