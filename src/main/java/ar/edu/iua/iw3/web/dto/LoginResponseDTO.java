package ar.edu.iua.iw3.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponseDTO(
        @Schema(description = "JWT firmado para enviar en Authorization") String accessToken,
        @Schema(example = "Bearer") String tokenType,
        @Schema(example = "3600", description = "Vigencia en segundos") long expiresIn) {
}
