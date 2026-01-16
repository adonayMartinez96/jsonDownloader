package com.grupoconsiti.emailextractor.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO para la respuesta de autenticación exitosa.
 * Contiene el token JWT y metadatos sobre la sesión del usuario.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuthResponseDTO {

    /**
     * Token JWT que contiene las credenciales encriptadas del usuario
     */
    private String token;

    /**
     * Dirección de correo electrónico del usuario (para mostrar en UI)
     */
    private String emailAddress;

    /**
     * Host IMAP al que está conectado (para mostrar en UI)
     */
    private String imapHost;

    /**
     * Timestamp de expiración del token (en milisegundos desde epoch)
     */
    private Long expiresAt;
}
