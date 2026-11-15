package ar.edu.iua.iw3.business;

import org.springframework.security.core.userdetails.UserDetailsService;

public interface IUserBusiness extends UserDetailsService {
    void createInitialUser(String username, String password);
}
