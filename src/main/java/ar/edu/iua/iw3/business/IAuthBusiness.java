package ar.edu.iua.iw3.business;

import ar.edu.iua.iw3.web.dto.LoginRequestDTO;
import ar.edu.iua.iw3.web.dto.LoginResponseDTO;

public interface IAuthBusiness {
    LoginResponseDTO login(LoginRequestDTO request);
}
