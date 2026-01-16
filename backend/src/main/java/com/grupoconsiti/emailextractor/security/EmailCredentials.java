package com.grupoconsiti.emailextractor.security;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * POJO que encapsula las credenciales de conexión IMAP de un usuario.
 * Esta clase se usa para almacenar y recuperar credenciales desde JWT tokens.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmailCredentials {

    /**
     * Host del servidor IMAP (ej: imap.gmail.com)
     */
    private String imapHost;

    /**
     * Puerto del servidor IMAP (ej: 993 para IMAPS)
     */
    private Integer imapPort;

    /**
     * Nombre de usuario / dirección de email
     */
    private String username;

    /**
     * Contraseña del correo electrónico o app password
     */
    private String password;

    /**
     * Indica si la conexión debe usar SSL/TLS
     */
    private Boolean sslEnabled;
}
