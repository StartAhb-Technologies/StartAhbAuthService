package edutech.backend.service;

import edutech.backend.dto.RequestDtos.ClientHrSignupRequest;
import edutech.backend.dto.ResponseDtos.HrResponse;

public interface ClientHrService {

    HrResponse signup(ClientHrSignupRequest request);

//    HrResponse login(ClientHrLoginRequest request);
}