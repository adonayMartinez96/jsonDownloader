package com.grupoconsiti.emailextractor.controller;

import com.grupoconsiti.emailextractor.dto.*;
import com.grupoconsiti.emailextractor.service.EmailService;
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
import org.springframework.web.bind.annotation.*;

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
    private final ZipService zipService;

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

            @Parameter(description = "Fecha inicial (formato: yyyy-MM-dd'T'HH:mm:ss)")
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fromDate,

            @Parameter(description = "Fecha final (formato: yyyy-MM-dd'T'HH:mm:ss)")
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime toDate
    ) {
        log.info("GET /api/v1/emails - page: {}, size: {}, fromDate: {}, toDate: {}",
                page, size, fromDate, toDate);

        List<EmailDTO> emails = emailService.getEmailsWithJsonAttachments(page, size, fromDate, toDate);
        long total = emailService.getTotalEmailsCount(fromDate, toDate);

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
        log.info("GET /api/v1/emails/{}/attachments", emailId);

        List<JsonAttachmentDTO> attachments = emailService.getJsonAttachments(emailId);

        ApiResponseDTO<List<JsonAttachmentDTO>> response = ApiResponseDTO.success(
                attachments,
                "Attachments retrieved successfully"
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

        JsonAttachmentDTO attachment = emailService.getAttachmentPreview(emailId, attachmentId);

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
        byte[] zipBytes = zipService.createZipFromAttachments(
                request.getAttachmentIds(),
                request.getZipFilename(),
                request.getIncludeManifest() != null ? request.getIncludeManifest() : true
        );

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
