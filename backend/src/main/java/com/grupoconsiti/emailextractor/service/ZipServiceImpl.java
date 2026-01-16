package com.grupoconsiti.emailextractor.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.grupoconsiti.emailextractor.dto.JsonAttachmentDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Implementation of ZipService for creating ZIP files from JSON attachments.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ZipServiceImpl implements ZipService {

    private final EmailService emailService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public byte[] createZipFromAttachments(List<String> attachmentIds, String zipFilename, boolean includeManifest) {
        log.info("Creating ZIP file with {} attachments", attachmentIds.size());

        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            List<Map<String, Object>> manifestEntries = new ArrayList<>();
            Set<String> usedFilenames = new HashSet<>();

            // Add each attachment to the ZIP
            for (String attachmentId : attachmentIds) {
                try {
                    JsonAttachmentDTO attachment = emailService.getAttachmentById(attachmentId);

                    if (attachment != null && attachment.getContent() != null) {
                        // Generate unique filename
                        String uniqueFilename = generateUniqueFilename(attachment.getFilename(), usedFilenames);
                        usedFilenames.add(uniqueFilename);

                        // Add file to ZIP
                        ZipEntry entry = new ZipEntry(uniqueFilename);
                        entry.setTime(System.currentTimeMillis());
                        zos.putNextEntry(entry);
                        zos.write(attachment.getContent().getBytes(StandardCharsets.UTF_8));
                        zos.closeEntry();

                        log.debug("Added {} to ZIP", uniqueFilename);

                        // Add to manifest
                        if (includeManifest) {
                            Map<String, Object> manifestEntry = new HashMap<>();
                            manifestEntry.put("filename", uniqueFilename);
                            manifestEntry.put("originalFilename", attachment.getFilename());
                            manifestEntry.put("emailId", attachment.getEmailId());
                            manifestEntry.put("attachmentId", attachment.getId());
                            manifestEntry.put("size", attachment.getSize());
                            manifestEntry.put("isValidJson", attachment.getIsValidJson());
                            manifestEntries.add(manifestEntry);
                        }
                    } else {
                        log.warn("Attachment {} not found or has no content", attachmentId);
                    }
                } catch (Exception e) {
                    log.error("Error processing attachment {}: {}", attachmentId, e.getMessage());
                    // Continue with other attachments
                }
            }

            // Add manifest file if requested
            if (includeManifest && !manifestEntries.isEmpty()) {
                Map<String, Object> manifest = new HashMap<>();
                manifest.put("generatedAt", LocalDateTime.now().format(DateTimeFormatter.ISO_DATE_TIME));
                manifest.put("totalFiles", manifestEntries.size());
                manifest.put("files", manifestEntries);

                String manifestJson = objectMapper.writerWithDefaultPrettyPrinter()
                        .writeValueAsString(manifest);

                ZipEntry manifestEntry = new ZipEntry("manifest.json");
                manifestEntry.setTime(System.currentTimeMillis());
                zos.putNextEntry(manifestEntry);
                zos.write(manifestJson.getBytes(StandardCharsets.UTF_8));
                zos.closeEntry();

                log.debug("Added manifest.json to ZIP");
            }

            zos.finish();
            log.info("ZIP file created successfully with {} files", usedFilenames.size());

        } catch (IOException e) {
            log.error("Error creating ZIP file: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to create ZIP file", e);
        }

        return baos.toByteArray();
    }

    /**
     * Generates a unique filename to avoid duplicates in the ZIP.
     */
    private String generateUniqueFilename(String originalFilename, Set<String> usedFilenames) {
        if (!usedFilenames.contains(originalFilename)) {
            return originalFilename;
        }

        String nameWithoutExt = originalFilename;
        String extension = "";

        int lastDot = originalFilename.lastIndexOf('.');
        if (lastDot > 0) {
            nameWithoutExt = originalFilename.substring(0, lastDot);
            extension = originalFilename.substring(lastDot);
        }

        int counter = 1;
        String newFilename;
        do {
            newFilename = nameWithoutExt + "_" + counter + extension;
            counter++;
        } while (usedFilenames.contains(newFilename));

        return newFilename;
    }
}
