package com.grupoconsiti.emailextractor.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Servicio para gestionar JWT tokens y encriptación de credenciales.
 *
 * Responsabilidades:
 * - Generar tokens JWT con credenciales IMAP encriptadas
 * - Validar y parsear tokens JWT
 * - Encriptar/desencriptar credenciales usando AES-256
 */
@Service
@Slf4j
public class JwtService {

    @Value("${api.security.multi-user.jwt.secret:change-this-secret-256-bit-minimum-length-required}")
    private String jwtSecret;

    @Value("${api.security.multi-user.jwt.expiration-hours:8}")
    private Integer expirationHours;

    @Value("${api.security.multi-user.credential-encryption.secret-key:change-this-32-byte-key-12345}")
    private String encryptionKey;

    private static final String AES_ALGORITHM = "AES";
    private static final String AES_TRANSFORMATION = "AES/ECB/PKCS5Padding";

    /**
     * Genera un token JWT que contiene las credenciales IMAP encriptadas del usuario.
     *
     * @param credentials Las credenciales IMAP del usuario
     * @return Token JWT como string
     */
    public String generateToken(EmailCredentials credentials) {
        try {
            Map<String, Object> claims = new HashMap<>();

            // Encriptar credenciales sensibles
            claims.put("imapHost", credentials.getImapHost());
            claims.put("imapPort", credentials.getImapPort());
            claims.put("username", encryptCredential(credentials.getUsername()));
            claims.put("password", encryptCredential(credentials.getPassword()));
            claims.put("sslEnabled", credentials.getSslEnabled());

            // Usar email como subject del token
            String subject = credentials.getUsername();

            Date now = new Date();
            Date expiryDate = new Date(now.getTime() + (expirationHours * 60 * 60 * 1000));

            return Jwts.builder()
                    .claims(claims)
                    .subject(subject)
                    .issuedAt(now)
                    .expiration(expiryDate)
                    .signWith(getSigningKey())
                    .compact();

        } catch (Exception e) {
            log.error("Error generando token JWT", e);
            throw new RuntimeException("Error generando token de autenticación", e);
        }
    }

    /**
     * Extrae las credenciales IMAP desde un token JWT.
     *
     * @param token El token JWT
     * @return Las credenciales IMAP desencriptadas
     */
    public EmailCredentials extractCredentials(String token) {
        try {
            Claims claims = extractAllClaims(token);

            return EmailCredentials.builder()
                    .imapHost(claims.get("imapHost", String.class))
                    .imapPort(claims.get("imapPort", Integer.class))
                    .username(decryptCredential(claims.get("username", String.class)))
                    .password(decryptCredential(claims.get("password", String.class)))
                    .sslEnabled(claims.get("sslEnabled", Boolean.class))
                    .build();

        } catch (Exception e) {
            log.error("Error extrayendo credenciales del token", e);
            throw new RuntimeException("Token inválido o expirado", e);
        }
    }

    /**
     * Valida un token JWT.
     *
     * @param token El token a validar
     * @return true si el token es válido y no ha expirado
     */
    public boolean validateToken(String token) {
        try {
            Claims claims = extractAllClaims(token);
            return !isTokenExpired(claims);
        } catch (Exception e) {
            log.warn("Token inválido: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Extrae la fecha de expiración del token.
     *
     * @param token El token JWT
     * @return Fecha de expiración en milisegundos desde epoch
     */
    public Long getExpirationTime(String token) {
        try {
            Claims claims = extractAllClaims(token);
            return claims.getExpiration().getTime();
        } catch (Exception e) {
            log.error("Error obteniendo tiempo de expiración", e);
            return null;
        }
    }

    /**
     * Encripta una credencial usando AES-256.
     *
     * @param value El valor a encriptar
     * @return El valor encriptado en Base64
     */
    public String encryptCredential(String value) {
        try {
            SecretKey secretKey = getEncryptionKey();
            Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, secretKey);
            byte[] encryptedBytes = cipher.doFinal(value.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(encryptedBytes);
        } catch (Exception e) {
            log.error("Error encriptando credencial", e);
            throw new RuntimeException("Error en encriptación", e);
        }
    }

    /**
     * Desencripta una credencial encriptada con AES-256.
     *
     * @param encryptedValue El valor encriptado en Base64
     * @return El valor original desencriptado
     */
    public String decryptCredential(String encryptedValue) {
        try {
            SecretKey secretKey = getEncryptionKey();
            Cipher cipher = Cipher.getInstance(AES_TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, secretKey);
            byte[] decryptedBytes = cipher.doFinal(Base64.getDecoder().decode(encryptedValue));
            return new String(decryptedBytes, StandardCharsets.UTF_8);
        } catch (Exception e) {
            log.error("Error desencriptando credencial", e);
            throw new RuntimeException("Error en desencriptación", e);
        }
    }

    // --- Métodos privados auxiliares ---

    private Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    private boolean isTokenExpired(Claims claims) {
        return claims.getExpiration().before(new Date());
    }

    private SecretKey getSigningKey() {
        // Asegurar que la clave tenga al menos 256 bits
        byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            // Si la clave es muy corta, la expandimos (solo para desarrollo)
            log.warn("JWT secret es muy corto. Use al menos 256 bits en producción.");
            byte[] expandedKey = new byte[32];
            System.arraycopy(keyBytes, 0, expandedKey, 0, Math.min(keyBytes.length, 32));
            keyBytes = expandedKey;
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    private SecretKey getEncryptionKey() {
        // La clave de encriptación debe ser exactamente 32 bytes para AES-256
        byte[] keyBytes = encryptionKey.getBytes(StandardCharsets.UTF_8);
        byte[] key = new byte[32]; // 256 bits
        System.arraycopy(keyBytes, 0, key, 0, Math.min(keyBytes.length, 32));
        return new SecretKeySpec(key, AES_ALGORITHM);
    }
}
