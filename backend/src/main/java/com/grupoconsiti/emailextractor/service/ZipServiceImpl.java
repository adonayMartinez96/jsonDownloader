package com.grupoconsiti.emailextractor.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.grupoconsiti.emailextractor.dto.JsonAttachmentDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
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
    private final GmailService gmailService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public byte[] createZipFromAttachments(List<String> attachmentIds, String zipFilename, boolean includeManifest) {
        log.info("========================================");
        log.info("📦 Creating ZIP file with {} attachment IDs", attachmentIds.size());
        log.info("========================================");

        boolean useGmail = isOAuth2Authenticated();
        log.info("Using {} to retrieve attachments", useGmail ? "Gmail API" : "IMAP");

        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            List<Map<String, Object>> manifestEntries = new ArrayList<>();
            Set<String> usedFilenames = new HashSet<>();
            int addedFiles = 0;

            // Add each attachment to the ZIP
            for (String attachmentId : attachmentIds) {
                try {
                    log.info("📄 Fetching attachment ID: {}", attachmentId);

                    // Use Gmail or IMAP based on authentication
                    JsonAttachmentDTO attachment = useGmail
                        ? gmailService.getAttachmentById(attachmentId)
                        : emailService.getAttachmentById(attachmentId);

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

                        addedFiles++;
                        log.info("   📥 Added to ZIP: {} ({} bytes)", uniqueFilename, attachment.getContent().length());

                        // Add to manifest
                        if (includeManifest) {
                            Map<String, Object> manifestEntry = new HashMap<>();
                            manifestEntry.put("filename", uniqueFilename);
                            manifestEntry.put("originalFilename", attachment.getFilename());
                            manifestEntry.put("emailId", attachment.getEmailId());
                            manifestEntry.put("attachmentId", attachment.getId());
                            manifestEntry.put("size", attachment.getContent().length());
                            manifestEntry.put("isValidJson", attachment.getIsValidJson());
                            manifestEntries.add(manifestEntry);
                        }
                    } else {
                        log.warn("   ⚠️ Attachment {} not found or has no content", attachmentId);
                    }
                } catch (Exception e) {
                    log.error("   ❌ Error processing attachment {}: {}", attachmentId, e.getMessage());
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

                log.info("📋 Added manifest.json to ZIP");
            }

            zos.finish();
            log.info("========================================");
            log.info("✅ ZIP created with {} JSON files", addedFiles);
            log.info("========================================");

        } catch (IOException e) {
            log.error("❌ Error creating ZIP file: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to create ZIP file", e);
        }

        return baos.toByteArray();
    }

    @Override
    public byte[] createZipFromAttachmentObjects(List<JsonAttachmentDTO> attachments, String zipFilename, boolean includeManifest) {
        log.info("========================================");
        log.info("📦 Creating ZIP file from {} attachment objects", attachments.size());
        log.info("========================================");

        boolean useGmail = isOAuth2Authenticated();
        log.info("Using {} for downloading content", useGmail ? "Gmail API" : "IMAP");

        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            List<Map<String, Object>> manifestEntries = new ArrayList<>();
            Set<String> usedFilenames = new HashSet<>();
            Set<String> processedEmailIds = new HashSet<>();
            int addedFiles = 0;

            // Group attachments by emailId and download ALL attachments for each email
            for (JsonAttachmentDTO attachment : attachments) {
                try {
                    if (attachment == null || attachment.getEmailId() == null) {
                        log.warn("⚠️ Null attachment or emailId, skipping");
                        continue;
                    }

                    String emailId = attachment.getEmailId();

                    // Skip if we already processed this email
                    if (processedEmailIds.contains(emailId)) {
                        log.info("📄 Email {} already processed, skipping", emailId);
                        continue;
                    }

                    log.info("📄 Processing email: {}", emailId);
                    processedEmailIds.add(emailId);

                    // Download ALL attachments for this email (with real content)
                    List<JsonAttachmentDTO> emailAttachments = useGmail
                        ? gmailService.getJsonAttachments(emailId)
                        : emailService.getJsonAttachments(emailId);

                    log.info("   ⬇️ Downloaded {} attachments for email", emailAttachments.size());

                    // Add ALL downloaded attachments to ZIP
                    for (JsonAttachmentDTO downloaded : emailAttachments) {
                        if (downloaded.getContent() != null && !downloaded.getContent().isEmpty()) {
                            // Generate unique filename
                            String uniqueFilename = generateUniqueFilename(downloaded.getFilename(), usedFilenames);
                            usedFilenames.add(uniqueFilename);

                            // Add file to ZIP
                            ZipEntry entry = new ZipEntry(uniqueFilename);
                            entry.setTime(System.currentTimeMillis());
                            zos.putNextEntry(entry);
                            zos.write(downloaded.getContent().getBytes(StandardCharsets.UTF_8));
                            zos.closeEntry();

                            addedFiles++;
                            log.info("   📥 Added to ZIP: {} ({} bytes)", uniqueFilename, downloaded.getContent().length());

                            // Add to manifest
                            if (includeManifest) {
                                Map<String, Object> manifestEntry = new HashMap<>();
                                manifestEntry.put("filename", uniqueFilename);
                                manifestEntry.put("originalFilename", downloaded.getFilename());
                                manifestEntry.put("emailId", downloaded.getEmailId());
                                manifestEntry.put("attachmentId", downloaded.getId());
                                manifestEntry.put("size", downloaded.getContent().length());
                                manifestEntry.put("isValidJson", downloaded.getIsValidJson());
                                manifestEntries.add(manifestEntry);
                            }
                        } else {
                            log.warn("   ⚠️ No content for: {}", downloaded.getFilename());
                        }
                    }
                } catch (Exception e) {
                    log.error("❌ Error processing attachment: {}", e.getMessage());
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

                log.info("📋 Added manifest.json to ZIP");
            }

            zos.finish();
            log.info("========================================");
            log.info("✅ ZIP created with {} JSON files", addedFiles);
            log.info("========================================");

        } catch (IOException e) {
            log.error("❌ Error creating ZIP file: {}", e.getMessage(), e);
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

    /**
     * Check if the current user is authenticated via OAuth2 (Gmail).
     */
    private boolean isOAuth2Authenticated() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication instanceof OAuth2AuthenticationToken;
    }
}
