package com.grupoconsiti.emailextractor.controller;

import com.grupoconsiti.emailextractor.dto.*;
import com.grupoconsiti.emailextractor.service.EmailService;
import com.grupoconsiti.emailextractor.service.GmailService;
import com.grupoconsiti.emailextractor.service.ZipService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * REST Controller for email and JSON attachment operations.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Tag(name = "Email JSON Extractor", description = "API para extraer archivos JSON de correos electrónicos")
@SecurityRequirement(name = "basicAuth")
@SecurityRequirement(name = "apiKey")
public class EmailController {

    private final EmailService emailService;
    private final GmailService gmailService;
    private final ZipService zipService;

    /**
     * Checks if the current user is authenticated via OAuth2.
     */
    private boolean isOAuth2Authenticated() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication instanceof OAuth2AuthenticationToken;
    }

    /**
     * Get current authenticated user information.
     */
    @GetMapping("/user")
    @Operation(summary = "Obtener información del usuario autenticado",
            description = "Obtiene la información del usuario actualmente autenticado (OAuth2 o Basic Auth)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Información del usuario obtenida exitosamente"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
    })
    public ResponseEntity<ApiResponseDTO<Map<String, Object>>> getUserInfo() {
        log.info("GET /api/v1/user - Getting authenticated user info");

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Map<String, Object> userInfo = new HashMap<>();

        if (authentication instanceof OAuth2AuthenticationToken) {
            OAuth2AuthenticationToken oauthToken = (OAuth2AuthenticationToken) authentication;
            var user = oauthToken.getPrincipal();

            userInfo.put("name", user.getAttribute("name"));
            userInfo.put("email", user.getAttribute("email"));
            userInfo.put("picture", user.getAttribute("picture"));
            userInfo.put("authType", "oauth2");
            userInfo.put("provider", oauthToken.getAuthorizedClientRegistrationId());
        } else {
            // Basic Auth or API Key
            userInfo.put("name", authentication.getName());
            userInfo.put("email", authentication.getName());
            userInfo.put("authType", "basic");
            userInfo.put("picture", null);
        }

        ApiResponseDTO<Map<String, Object>> response = ApiResponseDTO.success(
                userInfo,
                "User information retrieved successfully"
        );

        return ResponseEntity.ok(response);
    }

    /**
     * Health check endpoint.
     */
    @GetMapping("/health")
    @Operation(summary = "Health check", description = "Verifica el estado del servicio y la conexión al servidor de correo")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Servicio operativo"),
            @ApiResponse(responseCode = "503", description = "Servicio no disponible")
    })
    public ResponseEntity<ApiResponseDTO<Map<String, Object>>> healthCheck() {
        log.info("Health check requested");

        boolean emailConnected = emailService.testConnection();

        Map<String, Object> healthData = new HashMap<>();
        healthData.put("status", emailConnected ? "OK" : "DEGRADED");
        healthData.put("emailConnected", emailConnected);
        healthData.put("timestamp", LocalDateTime.now());

        ApiResponseDTO<Map<String, Object>> response = ApiResponseDTO.success(healthData,
                emailConnected ? "Service is healthy" : "Email connection failed");

        return ResponseEntity.ok(response);
    }

    /**
     * Test endpoint - Get only 5 emails for debugging.
     */
    @GetMapping("/emails/test")
    @Operation(summary = "Test endpoint - 5 correos para debug",
            description = "Endpoint de prueba que devuelve solo 5 correos con logs detallados")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lista de correos de prueba obtenida exitosamente"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
    })
    public ResponseEntity<ApiResponseDTO<List<EmailDTO>>> getTestEmails() {
        log.info("==== TEST ENDPOINT START ====");
        log.info("GET /api/v1/emails/test - Fetching only 5 emails for debugging");

        List<EmailDTO> emails;

        // Use Gmail API if OAuth2 authenticated, otherwise use IMAP
        if (isOAuth2Authenticated()) {
            log.info("✓ Using Gmail API (OAuth2 authenticated)");
            emails = gmailService.getEmailsWithJsonAttachments(0, 5, null, null);
            log.info("✓ Gmail API returned {} emails", emails.size());
        } else {
            log.info("✓ Using IMAP (Basic Auth)");
            emails = emailService.getEmailsWithJsonAttachments(0, 5, null, null);
            log.info("✓ IMAP returned {} emails", emails.size());
        }

        // Log each email for debugging
        for (int i = 0; i < emails.size(); i++) {
            EmailDTO email = emails.get(i);
            log.info("  Email {}: subject='{}', from='{}', attachments={}",
                i + 1, email.getSubject(), email.getFrom(), email.getJsonAttachmentCount());
        }

        ApiResponseDTO<List<EmailDTO>> response = ApiResponseDTO.success(
            emails,
            "Test endpoint - returned " + emails.size() + " emails"
        );

        log.info("✓ Response created successfully");
        log.info("  - status: {}", response.getStatus());
        log.info("  - message: {}", response.getMessage());
        log.info("  - data size: {}", response.getData() != null ? response.getData().size() : 0);
        log.info("==== TEST ENDPOINT END ====");

        return ResponseEntity.ok(response);
    }

    /**
     * List emails with JSON attachments.
     */
    @GetMapping("/emails")
    @Operation(summary = "Listar correos con adjuntos JSON",
            description = "Obtiene una lista paginada de correos que contienen archivos JSON adjuntos")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lista de correos obtenida exitosamente",
                    content = @Content(schema = @Schema(implementation = ApiResponseDTO.class))),
            @ApiResponse(responseCode = "401", description = "No autorizado"),
            @ApiResponse(responseCode = "503", description = "Error de conexión con el servidor de correo")
    })
    public ResponseEntity<ApiResponseDTO<List<EmailDTO>>> getEmails(
            @Parameter(description = "Número de página (0-based)")
            @RequestParam(defaultValue = "0") int page,

            @Parameter(description = "Tamaño de página")
            @RequestParam(defaultValue = "20") int size,

            @Parameter(description = "Fecha inicial (formato: yyyy-MM-dd)")
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,

            @Parameter(description = "Fecha final (formato: yyyy-MM-dd)")
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate
    ) {
        log.info("GET /api/v1/emails - page: {}, size: {}, fromDate: {}, toDate: {}",
                page, size, fromDate, toDate);

        List<EmailDTO> emails;
        long total;

        // Use Gmail API if OAuth2 authenticated, otherwise use IMAP
        if (isOAuth2Authenticated()) {
            log.info("Using Gmail API (OAuth2)");
            emails = gmailService.getEmailsWithJsonAttachments(page, size, fromDate, toDate);
            total = emails.size(); // Gmail API doesn't provide total count easily
        } else {
            log.info("Using IMAP");
            emails = emailService.getEmailsWithJsonAttachments(page, size, fromDate, toDate);
            total = emailService.getTotalEmailsCount(fromDate, toDate);
        }

        ApiResponseDTO<List<EmailDTO>> response = ApiResponseDTO.success(emails, total, page, size);

        return ResponseEntity.ok(response);
    }

    /**
     * Get JSON attachments from a specific email.
     */
    @GetMapping("/emails/{emailId}/attachments")
    @Operation(summary = "Listar adjuntos JSON de un correo",
            description = "Obtiene la lista de archivos JSON adjuntos de un correo específico")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Lista de adjuntos obtenida exitosamente"),
            @ApiResponse(responseCode = "404", description = "Correo no encontrado"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
    })
    public ResponseEntity<ApiResponseDTO<List<JsonAttachmentDTO>>> getEmailAttachments(
            @Parameter(description = "ID del correo electrónico")
            @PathVariable String emailId
    ) {
        log.info("🔍 GET /api/v1/emails/{}/attachments", emailId);

        List<JsonAttachmentDTO> attachments;

        // Use Gmail API if OAuth2 authenticated, otherwise use IMAP
        if (isOAuth2Authenticated()) {
            log.info("✅ Using Gmail API to get attachments for email: {}", emailId);
            attachments = gmailService.getJsonAttachments(emailId);
        } else {
            log.info("📧 Using IMAP to get attachments for email: {}", emailId);
            attachments = emailService.getJsonAttachments(emailId);
        }

        // DEBUG: Log content status
        log.info("📦 Returning {} attachments:", attachments.size());
        for (JsonAttachmentDTO att : attachments) {
            log.info("   - {}: content={}", att.getFilename(),
                att.getContent() != null ? att.getContent().length() + " chars" : "NULL");
        }

        ApiResponseDTO<List<JsonAttachmentDTO>> response = ApiResponseDTO.success(
                attachments,
                "Attachments retrieved successfully"
        );

        return ResponseEntity.ok(response);
    }

    /**
     * Get specific JSON attachment content by email ID and attachment ID.
     */
    @GetMapping("/emails/{emailId}/attachments/{attachmentId}")
    @Operation(summary = "Obtener adjunto JSON específico",
            description = "Obtiene el contenido de un archivo JSON adjunto específico")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Adjunto obtenido exitosamente"),
            @ApiResponse(responseCode = "404", description = "Adjunto no encontrado"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
    })
    public ResponseEntity<ApiResponseDTO<JsonAttachmentDTO>> getSpecificAttachment(
            @Parameter(description = "ID del correo electrónico")
            @PathVariable String emailId,

            @Parameter(description = "ID del adjunto")
            @PathVariable String attachmentId
    ) {
        log.info("GET /api/v1/emails/{}/attachments/{}", emailId, attachmentId);
        log.info("Attachment ID received (length: {}): {}", attachmentId.length(), attachmentId);

        // Try URL decoding just in case
        String decodedAttachmentId = attachmentId;
        try {
            decodedAttachmentId = java.net.URLDecoder.decode(attachmentId, "UTF-8");
            log.info("Attachment ID after URL decode: {}", decodedAttachmentId);
        } catch (Exception e) {
            log.warn("Could not URL decode attachment ID: {}", e.getMessage());
        }

        JsonAttachmentDTO attachment;

        // Use Gmail API if OAuth2 authenticated, otherwise use IMAP
        if (isOAuth2Authenticated()) {
            log.info("Using Gmail API to get attachment: {}", decodedAttachmentId);
            attachment = gmailService.getAttachmentPreview(emailId, decodedAttachmentId);
        } else {
            log.info("Using IMAP to get attachment: {}", decodedAttachmentId);
            attachment = emailService.getAttachmentPreview(emailId, decodedAttachmentId);
        }

        ApiResponseDTO<JsonAttachmentDTO> response = ApiResponseDTO.success(
                attachment,
                "Attachment retrieved successfully"
        );

        return ResponseEntity.ok(response);
    }

    /**
     * Preview JSON attachment content.
     */
    @GetMapping("/emails/{emailId}/attachments/{attachmentId}/preview")
    @Operation(summary = "Vista previa del contenido JSON",
            description = "Obtiene el contenido de un archivo JSON adjunto para vista previa")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Contenido obtenido exitosamente"),
            @ApiResponse(responseCode = "404", description = "Adjunto no encontrado"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
    })
    public ResponseEntity<ApiResponseDTO<JsonAttachmentDTO>> previewAttachment(
            @Parameter(description = "ID del correo electrónico")
            @PathVariable String emailId,

            @Parameter(description = "ID del adjunto")
            @PathVariable String attachmentId
    ) {
        log.info("GET /api/v1/emails/{}/attachments/{}/preview", emailId, attachmentId);

        JsonAttachmentDTO attachment;

        // Use Gmail API if OAuth2 authenticated, otherwise use IMAP
        if (isOAuth2Authenticated()) {
            log.info("Using Gmail API for preview: {}", attachmentId);
            attachment = gmailService.getAttachmentPreview(emailId, attachmentId);
        } else {
            log.info("Using IMAP for preview: {}", attachmentId);
            attachment = emailService.getAttachmentPreview(emailId, attachmentId);
        }

        ApiResponseDTO<JsonAttachmentDTO> response = ApiResponseDTO.success(
                attachment,
                "Attachment preview retrieved successfully"
        );

        return ResponseEntity.ok(response);
    }

    /**
     * Download selected JSON attachments as ZIP.
     */
    @PostMapping("/emails/download")
    @Operation(summary = "Descargar adjuntos seleccionados en ZIP",
            description = "Genera y descarga un archivo ZIP con los archivos JSON seleccionados")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "ZIP generado exitosamente",
                    content = @Content(mediaType = "application/zip")),
            @ApiResponse(responseCode = "400", description = "Solicitud inválida"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
    })
    public ResponseEntity<byte[]> downloadAttachments(
            @Parameter(description = "Solicitud de descarga con IDs de adjuntos")
            @Valid @RequestBody DownloadRequestDTO request
    ) {
        log.info("POST /api/v1/emails/download - attachments: {}", request.getAttachmentIds().size());

        if (request.getAttachmentIds().isEmpty()) {
            throw new IllegalArgumentException("Attachment IDs list cannot be empty");
        }

        // Generate ZIP file
        byte[] zipBytes;

        // Use fast mode if attachment objects are provided (content already loaded)
        if (request.getAttachments() != null && !request.getAttachments().isEmpty()) {
            log.info("Using FAST mode - attachments with content provided");
            zipBytes = zipService.createZipFromAttachmentObjects(
                    request.getAttachments(),
                    request.getZipFilename(),
                    request.getIncludeManifest() != null ? request.getIncludeManifest() : true
            );
        } else {
            log.info("Using SLOW mode - fetching attachments by ID");
            zipBytes = zipService.createZipFromAttachments(
                    request.getAttachmentIds(),
                    request.getZipFilename(),
                    request.getIncludeManifest() != null ? request.getIncludeManifest() : true
            );
        }

        // Generate filename
        String filename = request.getZipFilename() != null && !request.getZipFilename().isEmpty()
                ? request.getZipFilename() + ".zip"
                : "json-attachments-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".zip";

        // Set headers
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
        headers.setContentDispositionFormData("attachment", filename);
        headers.setContentLength(zipBytes.length);

        log.info("ZIP file generated: {} ({} bytes)", filename, zipBytes.length);

        return new ResponseEntity<>(zipBytes, headers, HttpStatus.OK);
    }

    /**
     * Get attachment by ID (without knowing the email ID).
     */
    @GetMapping("/attachments/{attachmentId}")
    @Operation(summary = "Obtener adjunto por ID",
            description = "Obtiene un adjunto JSON específico por su ID único")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Adjunto obtenido exitosamente"),
            @ApiResponse(responseCode = "404", description = "Adjunto no encontrado"),
            @ApiResponse(responseCode = "401", description = "No autorizado")
    })
    public ResponseEntity<ApiResponseDTO<JsonAttachmentDTO>> getAttachmentById(
            @Parameter(description = "ID del adjunto")
            @PathVariable String attachmentId
    ) {
        log.info("GET /api/v1/attachments/{}", attachmentId);

        JsonAttachmentDTO attachment = emailService.getAttachmentById(attachmentId);

        ApiResponseDTO<JsonAttachmentDTO> response = ApiResponseDTO.success(
                attachment,
                "Attachment retrieved successfully"
        );

        return ResponseEntity.ok(response);
    }
}
