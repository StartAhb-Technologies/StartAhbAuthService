package edutech.backend.service;

import edutech.backend.dto.ApiResponse;
import edutech.backend.dto.RequestDtos.ClientSignupRequest;

import java.util.Map;

public interface ClientService {

    ApiResponse<Map<String, String>> registerClient(ClientSignupRequest request);
//    ApiResponse<Map<String, String>> loginClient(ClientLoginRequest request);

}