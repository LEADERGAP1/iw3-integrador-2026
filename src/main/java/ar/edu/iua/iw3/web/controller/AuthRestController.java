package ar.edu.iua.iw3.web.controller;

import ar.edu.iua.iw3.business.IAuthBusiness;
import ar.edu.iua.iw3.web.dto.LoginRequestDTO;
import ar.edu.iua.iw3.web.dto.LoginResponseDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@Tag(name = "00 - Autenticación", description = "Login de usuarios, independiente de la activación de carga")
public class AuthRestController {
    private final IAuthBusiness business;

    public AuthRestController(IAuthBusiness business) {
        this.business = business;
    }

    @SecurityRequirements
    @Operation(summary = "Iniciar sesión y obtener un JWT")
    @ApiResponse(responseCode = "200", description = "Autenticación correcta", content = @Content(
            mediaType = "application/json", schema = @Schema(implementation = LoginResponseDTO.class)))
    @ApiResponse(responseCode = "401", description = "Credenciales inválidas", content = @Content(
            mediaType = "application/json", examples = @ExampleObject(value = "{\"mensaje\":\"Credenciales inválidas\"}")))
    @PostMapping("/api/v1/login")
    public ResponseEntity<?> login(@RequestBody LoginRequestDTO request) {
        try {
            return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .header(HttpHeaders.PRAGMA, "no-cache").body(business.login(request));
        } catch (AuthenticationServiceException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("mensaje", "Error interno al autenticar"));
        } catch (AuthenticationException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .body(Map.of("mensaje", "Credenciales inválidas"));
        }
    }
}
