package com.grupoconsiti.emailextractor.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO para la solicitud de autenticación con credenciales de correo electrónico.
 * El usuario proporciona sus credenciales IMAP para conectarse a su buzón.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthRequestDTO {

    @NotBlank(message = "La dirección de correo electrónico es requerida")
    @Email(message = "La dirección de correo electrónico debe ser válida")
    private String emailAddress;

    @NotBlank(message = "La contraseña del correo es requerida")
    private String emailPassword;

    @NotBlank(message = "El host IMAP es requerido")
    private String imapHost;

    @NotNull(message = "El puerto IMAP es requerido")
    private Integer imapPort;

    private Boolean sslEnabled = true; // Por defecto SSL habilitado
}
