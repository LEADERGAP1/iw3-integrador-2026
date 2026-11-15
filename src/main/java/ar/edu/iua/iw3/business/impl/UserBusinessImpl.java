package ar.edu.iua.iw3.business.impl;

import ar.edu.iua.iw3.business.IUserBusiness;
import ar.edu.iua.iw3.model.User;
import ar.edu.iua.iw3.model.persistence.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class UserBusinessImpl implements IUserBusiness {
    private final UserRepository repository;
    private final PasswordEncoder encoder;

    public UserBusinessImpl(UserRepository repository, PasswordEncoder encoder) {
        this.repository = repository;
        this.encoder = encoder;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) {
        User user = repository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("Credenciales inválidas"));
        return new org.springframework.security.core.userdetails.User(
                user.getUsername(), user.getPassword(), List.of());
    }

    @Override
    @Transactional
    public void createInitialUser(String username, String password) {
        if (username == null || username.isBlank() || username.length() > 100
                || !username.equals(username.trim()) || password == null
                || password.isBlank() || password.length() < 12
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException(
                    "Configure usuario inicial y contraseña de al menos 12 caracteres y hasta 72 bytes UTF-8");
        }
        // Repetir el arranque no cambia las credenciales de un usuario existente.
        if (repository.findByUsername(username).isPresent()) {
            return;
        }
        User user = new User();
        user.setUsername(username);
        user.setPassword(encoder.encode(password));
        repository.save(user);
    }
}
