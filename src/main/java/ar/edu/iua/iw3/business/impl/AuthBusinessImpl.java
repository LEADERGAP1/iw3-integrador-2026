package ar.edu.iua.iw3.business.impl;

import ar.edu.iua.iw3.business.IAuthBusiness;
import ar.edu.iua.iw3.security.JwtService;
import ar.edu.iua.iw3.web.dto.LoginRequestDTO;
import ar.edu.iua.iw3.web.dto.LoginResponseDTO;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;

@Service
public class AuthBusinessImpl implements IAuthBusiness {
    private final AuthenticationManager manager;
    private final JwtService tokens;

    public AuthBusinessImpl(AuthenticationManager manager, JwtService tokens) {
        this.manager = manager;
        this.tokens = tokens;
    }

    @Override
    public LoginResponseDTO login(LoginRequestDTO request) {
        if (request == null || request.getUsername() == null || request.getUsername().isBlank()
                || request.getUsername().length() > 100 || request.getPassword() == null
                || request.getPassword().isBlank()
                || request.getPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadCredentialsException("Credenciales inválidas");
        }
        var authentication = manager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                request.getUsername(), request.getPassword()));
        return tokens.issue(authentication.getName());
    }
}
