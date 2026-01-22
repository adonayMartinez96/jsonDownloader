package com.grupoconsiti.emailextractor.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.model.ListMessagesResponse;
import com.google.api.services.gmail.model.Message;
import com.google.api.services.gmail.model.MessagePart;
import com.google.api.services.gmail.model.MessagePartBody;
import com.grupoconsiti.emailextractor.dto.EmailDTO;
import com.grupoconsiti.emailextractor.dto.JsonAttachmentDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service for accessing Gmail API using OAuth2 authentication.
 */
@Slf4j
@Service
public class GmailService {

    private static final String APPLICATION_NAME = "Email JSON Extractor";
    private static final JsonFactory JSON_FACTORY = GsonFactory.getDefaultInstance();

    private final OAuth2AuthorizedClientService authorizedClientService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public GmailService(OAuth2AuthorizedClientService authorizedClientService) {
        this.authorizedClientService = authorizedClientService;
    }

    /**
     * Creates a Gmail service instance using the OAuth2 access token.
     */
    private Gmail getGmailService() throws GeneralSecurityException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (!(authentication instanceof OAuth2AuthenticationToken)) {
            throw new IllegalStateException("User is not authenticated with OAuth2");
        }

        OAuth2AuthenticationToken oauthToken = (OAuth2AuthenticationToken) authentication;
        OAuth2AuthorizedClient client = authorizedClientService.loadAuthorizedClient(
            oauthToken.getAuthorizedClientRegistrationId(),
            oauthToken.getName()
        );

        if (client == null) {
            throw new IllegalStateException("OAuth2 client not found");
        }

        String accessToken = client.getAccessToken().getTokenValue();

        NetHttpTransport httpTransport = GoogleNetHttpTransport.newTrustedTransport();

        return new Gmail.Builder(httpTransport, JSON_FACTORY, request -> {
            request.getHeaders().setAuthorization("Bearer " + accessToken);
        })
        .setApplicationName(APPLICATION_NAME)
        .build();
    }

    /**
     * Get current authenticated user's email.
     */
    private String getUserEmail() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof OAuth2AuthenticationToken) {
            OAuth2AuthenticationToken oauthToken = (OAuth2AuthenticationToken) authentication;
            OAuth2User user = oauthToken.getPrincipal();
            return user.getAttribute("email");
        }
        return "me";
    }

    /**
     * Retrieves emails with JSON attachments from Gmail.
     */
    public List<EmailDTO> getEmailsWithJsonAttachments(int page, int size, LocalDate fromDate, LocalDate toDate) {
        List<EmailDTO> emails = new ArrayList<>();

        try {
            Gmail service = getGmailService();
            String userId = getUserEmail();

            // Build query to search for emails with JSON attachments
            StringBuilder query = new StringBuilder();
            query.append("has:attachment filename:json");

            if (fromDate != null) {
                long timestamp = fromDate.atStartOfDay(ZoneId.systemDefault()).toEpochSecond();
                query.append(" after:").append(timestamp);
            }

            if (toDate != null) {
                long timestamp = toDate.atStartOfDay(ZoneId.systemDefault()).toEpochSecond();
                query.append(" before:").append(timestamp);
            }

            log.info("Searching Gmail with query: {}", query);

            // List messages
            Gmail.Users.Messages.List request = service.users().messages().list(userId)
                .setQ(query.toString())
                .setMaxResults((long) size);

            ListMessagesResponse response = request.execute();
            List<Message> messages = response.getMessages();

            if (messages == null || messages.isEmpty()) {
                log.info("No messages found with JSON attachments");
                return emails;
            }

            log.info("Found {} messages with JSON attachments", messages.size());

            // FAST MODE: Get only essential metadata, load attachments on-demand
            for (Message message : messages) {
                try {
                    Message metadataMessage = service.users().messages()
                        .get(userId, message.getId())
                        .setFormat("metadata")
                        .setMetadataHeaders(List.of("From", "To", "Subject", "Date"))
                        .execute();

                    EmailDTO emailDTO = convertMetadataToEmailDTO(metadataMessage);
                    if (emailDTO != null) {
                        emails.add(emailDTO);
                    }
                } catch (Exception e) {
                    log.error("Error processing message {}: {}", message.getId(), e.getMessage());
                }
            }

        } catch (Exception e) {
            log.error("Error retrieving emails from Gmail: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to retrieve emails from Gmail", e);
        }

        return emails;
    }

    /**
     * Converts Gmail Message (metadata format) to EmailDTO - FAST version.
     * Creates placeholder attachments that will be loaded on-demand.
     */
    private EmailDTO convertMetadataToEmailDTO(Message message) {
        try {
            EmailDTO emailDTO = new EmailDTO();
            emailDTO.setId(message.getId());

            // Extract headers
            Map<String, String> headers = new HashMap<>();
            if (message.getPayload() != null && message.getPayload().getHeaders() != null) {
                for (var header : message.getPayload().getHeaders()) {
                    headers.put(header.getName(), header.getValue());
                }
            }

            emailDTO.setSubject(headers.getOrDefault("Subject", "No Subject"));
            emailDTO.setFrom(headers.getOrDefault("From", "Unknown"));

            // Parse To as a list
            String toHeader = headers.getOrDefault("To", "");
            emailDTO.setTo(toHeader.isEmpty() ? List.of() : List.of(toHeader));

            // Convert internal date to LocalDateTime
            if (message.getInternalDate() != null) {
                Instant instant = Instant.ofEpochMilli(message.getInternalDate());
                emailDTO.setReceivedDate(LocalDateTime.ofInstant(instant, ZoneId.systemDefault()));
            }

            // Create placeholder attachment - will be loaded on-demand via getJsonAttachments()
            List<JsonAttachmentDTO> placeholders = new ArrayList<>();
            JsonAttachmentDTO placeholder = new JsonAttachmentDTO();
            placeholder.setId("placeholder_" + message.getId());
            placeholder.setFilename("attachments.json");
            placeholder.setSize(0L);
            placeholder.setEmailId(message.getId());
            placeholder.setContent(null);
            placeholders.add(placeholder);

            emailDTO.setAttachments(placeholders);
            emailDTO.setJsonAttachmentCount(1); // We know there's at least one from the query

            return emailDTO;
        } catch (Exception e) {
            log.error("Error converting metadata to EmailDTO: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Converts Gmail Message to EmailDTO.
     */
    private EmailDTO convertToEmailDTO(Message message) {
        try {
            EmailDTO emailDTO = new EmailDTO();
            emailDTO.setId(message.getId());

            // Extract headers
            Map<String, String> headers = new HashMap<>();
            if (message.getPayload() != null && message.getPayload().getHeaders() != null) {
                for (var header : message.getPayload().getHeaders()) {
                    headers.put(header.getName(), header.getValue());
                }
            }

            emailDTO.setSubject(headers.getOrDefault("Subject", "No Subject"));
            emailDTO.setFrom(headers.getOrDefault("From", "Unknown"));

            // Parse To as a list
            String toHeader = headers.getOrDefault("To", "");
            emailDTO.setTo(toHeader.isEmpty() ? List.of() : List.of(toHeader));

            // Convert internal date to LocalDateTime
            if (message.getInternalDate() != null) {
                Instant instant = Instant.ofEpochMilli(message.getInternalDate());
                emailDTO.setReceivedDate(LocalDateTime.ofInstant(instant, ZoneId.systemDefault()));
            }

            // Extract JSON attachments
            List<JsonAttachmentDTO> jsonAttachments = new ArrayList<>();
            if (message.getPayload() != null) {
                extractJsonAttachments(message.getPayload(), jsonAttachments, message.getId());
            }
            emailDTO.setAttachments(jsonAttachments);
            emailDTO.setJsonAttachmentCount(jsonAttachments.size());

            return emailDTO;
        } catch (Exception e) {
            log.error("Error converting message to EmailDTO: {}", e.getMessage());
            return null;
        }
    }

    /**
     * Recursively extracts JSON attachments from message parts.
     * Now downloads content immediately to avoid URL encoding issues.
     */
    private void extractJsonAttachments(MessagePart part, List<JsonAttachmentDTO> attachments, String messageId) {
        if (part.getFilename() != null && !part.getFilename().isEmpty()
            && part.getFilename().toLowerCase().endsWith(".json")) {

            try {
                JsonAttachmentDTO attachment = new JsonAttachmentDTO();
                attachment.setFilename(part.getFilename());
                attachment.setSize(part.getBody().getSize() != null ? part.getBody().getSize().longValue() : 0L);
                attachment.setEmailId(messageId);

                // Generate attachment ID using the Gmail attachment ID
                String attachmentId = part.getBody().getAttachmentId() != null
                    ? part.getBody().getAttachmentId()
                    : messageId + "_" + part.getFilename().hashCode();
                attachment.setId(attachmentId);

                // DO NOT download content here for faster initial listing
                // Content will be downloaded on-demand when user clicks "Ver JSON"
                attachment.setContent(null);

                attachments.add(attachment);
                log.debug("Found JSON attachment: {}", part.getFilename());
            } catch (Exception e) {
                log.error("Error extracting JSON attachment: {}", e.getMessage());
            }
        }

        // Recursively check parts
        if (part.getParts() != null) {
            for (MessagePart subPart : part.getParts()) {
                extractJsonAttachments(subPart, attachments, messageId);
            }
        }
    }

    /**
     * Extracts JSON attachments AND downloads their content (for Ver JSON button).
     */
    private void extractJsonAttachmentsWithContent(Gmail service, String userEmail, MessagePart part,
                                                    List<JsonAttachmentDTO> attachments, String messageId) {
        // Log every part we examine
        log.info("🔍 Examining part: filename='{}', mimeType='{}'",
            part.getFilename(), part.getMimeType());

        if (part.getFilename() != null && !part.getFilename().isEmpty()
            && part.getFilename().toLowerCase().endsWith(".json")) {

            log.info("🎯 FOUND JSON FILE: {}", part.getFilename());

            try {
                JsonAttachmentDTO attachment = new JsonAttachmentDTO();
                attachment.setFilename(part.getFilename());
                attachment.setSize(part.getBody().getSize() != null ? part.getBody().getSize().longValue() : 0L);
                attachment.setEmailId(messageId);

                String attachmentId = part.getBody().getAttachmentId() != null
                    ? part.getBody().getAttachmentId()
                    : messageId + "_" + part.getFilename().hashCode();
                attachment.setId(attachmentId);
                log.info("   Attachment ID: {}", attachmentId);

                // DOWNLOAD content for Ver JSON
                if (part.getBody() != null && part.getBody().getAttachmentId() != null) {
                    try {
                        log.info("⬇️ DOWNLOADING content from Gmail API...");
                        log.info("   userEmail: {}", userEmail);
                        log.info("   messageId: {}", messageId);
                        log.info("   attachmentId: {}", part.getBody().getAttachmentId());

                        MessagePartBody attachmentBody = service.users().messages().attachments()
                            .get(userEmail, messageId, part.getBody().getAttachmentId())
                            .execute();

                        byte[] data = attachmentBody.decodeData();
                        if (data != null) {
                            String jsonContent = new String(data, java.nio.charset.StandardCharsets.UTF_8);
                            attachment.setContent(jsonContent);
                            log.info("✅ DOWNLOAD SUCCESS: {} bytes", jsonContent.length());
                            log.info("   Content preview: {}...", jsonContent.substring(0, Math.min(100, jsonContent.length())));
                        } else {
                            log.error("❌ decodeData() returned NULL!");
                            attachment.setContent("{\"error\": \"Datos decodificados son null\"}");
                        }
                    } catch (Exception e) {
                        log.error("❌ Error downloading attachment: {}", e.getMessage(), e);
                        attachment.setContent("{\"error\": \"" + e.getMessage() + "\"}");
                    }
                } else {
                    log.warn("⚠️ No attachmentId available, body={}, attachmentId={}",
                        part.getBody() != null, part.getBody() != null ? part.getBody().getAttachmentId() : "null");
                    attachment.setContent("{\"error\": \"Attachment ID no disponible\"}");
                }

                attachments.add(attachment);
                log.info("✅ Added attachment to list: {}", attachment.getFilename());
            } catch (Exception e) {
                log.error("❌ Error extracting JSON attachment with content: {}", e.getMessage(), e);
            }
        }

        // Recursively check parts
        if (part.getParts() != null) {
            log.info("🔄 Recursing into {} sub-parts...", part.getParts().size());
            for (MessagePart subPart : part.getParts()) {
                extractJsonAttachmentsWithContent(service, userEmail, subPart, attachments, messageId);
            }
        }
    }

    /**
     * Get JSON attachments for a specific email - downloads content for viewing.
     */
    public List<JsonAttachmentDTO> getJsonAttachments(String emailId) {
        log.info("========================================");
        log.info("🔍 getJsonAttachments CALLED");
        log.info("   emailId: {}", emailId);
        log.info("========================================");
        try {
            Gmail service = getGmailService();
            String userEmail = getUserEmail();
            log.info("📧 User email: {}", userEmail);

            log.info("📧 Fetching FULL message from Gmail API...");
            Message message = service.users().messages()
                .get(userEmail, emailId)
                .setFormat("full")
                .execute();
            log.info("✅ Message retrieved successfully");

            List<JsonAttachmentDTO> attachments = new ArrayList<>();
            if (message.getPayload() != null) {
                log.info("📦 Message has payload, extracting attachments WITH content...");
                log.info("   Payload mimeType: {}", message.getPayload().getMimeType());
                log.info("   Payload has parts: {}", message.getPayload().getParts() != null);
                if (message.getPayload().getParts() != null) {
                    log.info("   Number of parts: {}", message.getPayload().getParts().size());
                }

                // Use the version that DOWNLOADS content
                extractJsonAttachmentsWithContent(service, userEmail, message.getPayload(), attachments, message.getId());
            } else {
                log.warn("⚠️ Message payload is NULL!");
            }

            log.info("========================================");
            log.info("✅ EXTRACTION COMPLETE");
            log.info("   Total attachments found: {}", attachments.size());
            for (JsonAttachmentDTO att : attachments) {
                log.info("   📄 {}: content={}", att.getFilename(),
                    att.getContent() != null ? att.getContent().length() + " chars" : "❌ NULL");
            }
            log.info("========================================");
            return attachments;

        } catch (Exception e) {
            log.error("❌ Error getting attachments from Gmail: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to get attachments from Gmail", e);
        }
    }

    /**
     * Get attachment preview with content.
     */
    public JsonAttachmentDTO getAttachmentPreview(String emailId, String attachmentId) {
        try {
            log.info("=== getAttachmentPreview START ===");
            log.info("Email ID: {}", emailId);
            log.info("Attachment ID requested: {}", attachmentId);
            log.info("Attachment ID length: {}", attachmentId.length());

            Gmail service = getGmailService();
            String userEmail = getUserEmail();

            // First, get the message to find the attachment
            Message message = service.users().messages()
                .get(userEmail, emailId)
                .setFormat("full")
                .execute();

            log.info("Message retrieved successfully, searching for attachment...");

            JsonAttachmentDTO result = findAndDownloadAttachment(service, userEmail, message, emailId, attachmentId);

            if (result == null) {
                log.error("Attachment NOT FOUND in message");
                log.error("Requested ID: {}", attachmentId);
                throw new RuntimeException("Attachment not found: " + attachmentId);
            }

            log.info("Attachment found and downloaded successfully: {}", result.getFilename());
            return result;

        } catch (Exception e) {
            log.error("Error getting attachment preview from Gmail: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to get attachment preview from Gmail", e);
        }
    }

    /**
     * Recursively find and download attachment by ID.
     */
    private JsonAttachmentDTO findAndDownloadAttachment(Gmail service, String userEmail, Message message,
                                                         String messageId, String attachmentId) throws IOException {
        return findAttachmentInPart(service, userEmail, message.getPayload(), messageId, attachmentId);
    }

    /**
     * Recursively search for attachment in message parts.
     */
    private JsonAttachmentDTO findAttachmentInPart(Gmail service, String userEmail, MessagePart part,
                                                    String messageId, String requestedAttachmentId) throws IOException {
        if (part.getFilename() != null && !part.getFilename().isEmpty()
            && part.getFilename().toLowerCase().endsWith(".json")) {

            String partAttachmentId = part.getBody().getAttachmentId();

            // Log for debugging
            log.info("Checking attachment: filename={}", part.getFilename());
            log.info("  - Part Attachment ID: {}", partAttachmentId);
            log.info("  - Requested ID:       {}", requestedAttachmentId);
            log.info("  - IDs match: {}", partAttachmentId != null && partAttachmentId.equals(requestedAttachmentId));

            if (partAttachmentId != null && partAttachmentId.equals(requestedAttachmentId)) {
                // Found it! Download the attachment
                log.info("Found matching attachment: {}", part.getFilename());

                MessagePartBody attachmentBody = service.users().messages().attachments()
                    .get(userEmail, messageId, partAttachmentId)
                    .execute();

                byte[] data = attachmentBody.decodeData();
                String jsonContent = new String(data);

                // Validate it's valid JSON
                try {
                    objectMapper.readValue(jsonContent, Object.class);
                    log.debug("Valid JSON content in attachment: {}", part.getFilename());
                } catch (Exception e) {
                    log.warn("Invalid JSON in attachment: {}", part.getFilename());
                }

                JsonAttachmentDTO attachment = new JsonAttachmentDTO();
                attachment.setId(partAttachmentId);
                attachment.setFilename(part.getFilename());
                attachment.setSize((long) data.length);
                attachment.setEmailId(messageId);
                attachment.setContent(jsonContent);

                return attachment;
            }
        }

        // Recursively check parts
        if (part.getParts() != null) {
            for (MessagePart subPart : part.getParts()) {
                JsonAttachmentDTO found = findAttachmentInPart(service, userEmail, subPart, messageId, requestedAttachmentId);
                if (found != null) {
                    return found;
                }
            }
        }

        return null;
    }

    /**
     * Get attachment by ID - searches through all messages.
     * This is needed for ZIP download functionality.
     */
    public JsonAttachmentDTO getAttachmentById(String attachmentId) {
        try {
            log.info("Searching for attachment ID: {}", attachmentId);

            Gmail service = getGmailService();
            String userEmail = getUserEmail();

            // List all messages with JSON attachments
            ListMessagesResponse response = service.users().messages()
                .list(userEmail)
                .setQ("has:attachment filename:json")
                .setMaxResults(500L)
                .execute();

            List<com.google.api.services.gmail.model.Message> messages = response.getMessages();
            if (messages == null || messages.isEmpty()) {
                throw new RuntimeException("No messages found");
            }

            // Search through messages for the attachment
            for (com.google.api.services.gmail.model.Message msg : messages) {
                try {
                    Message fullMessage = service.users().messages()
                        .get(userEmail, msg.getId())
                        .setFormat("full")
                        .execute();

                    // Search in this message
                    JsonAttachmentDTO found = findAttachmentById(service, userEmail, fullMessage, attachmentId);
                    if (found != null) {
                        log.info("Found attachment: {} in message: {}", attachmentId, msg.getId());
                        return found;
                    }
                } catch (Exception e) {
                    log.warn("Error searching message {}: {}", msg.getId(), e.getMessage());
                }
            }

            throw new RuntimeException("Attachment not found: " + attachmentId);

        } catch (Exception e) {
            log.error("Error getting attachment by ID: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to get attachment", e);
        }
    }

    /**
     * Recursively search for attachment by ID in a message.
     */
    private JsonAttachmentDTO findAttachmentById(Gmail service, String userEmail, Message message, String attachmentId) {
        if (message.getPayload() == null) {
            return null;
        }

        return findAttachmentByIdInPart(service, userEmail, message.getPayload(), message.getId(), attachmentId);
    }

    /**
     * Recursively search for attachment by ID in message parts.
     */
    private JsonAttachmentDTO findAttachmentByIdInPart(Gmail service, String userEmail, MessagePart part,
                                                        String messageId, String attachmentId) {
        if (part.getFilename() != null && !part.getFilename().isEmpty()
            && part.getFilename().toLowerCase().endsWith(".json")) {

            String partAttachmentId = part.getBody().getAttachmentId();

            if (partAttachmentId != null && partAttachmentId.equals(attachmentId)) {
                // Found it! Download the attachment
                try {
                    MessagePartBody attachmentBody = service.users().messages().attachments()
                        .get(userEmail, messageId, partAttachmentId)
                        .execute();

                    byte[] data = attachmentBody.decodeData();
                    String jsonContent = new String(data, java.nio.charset.StandardCharsets.UTF_8);

                    JsonAttachmentDTO attachment = new JsonAttachmentDTO();
                    attachment.setId(partAttachmentId);
                    attachment.setFilename(part.getFilename());
                    attachment.setSize((long) data.length);
                    attachment.setEmailId(messageId);
                    attachment.setContent(jsonContent);

                    return attachment;
                } catch (Exception e) {
                    log.error("Error downloading attachment: {}", e.getMessage());
                    return null;
                }
            }
        }

        // Recursively check parts
        if (part.getParts() != null) {
            for (MessagePart subPart : part.getParts()) {
                JsonAttachmentDTO found = findAttachmentByIdInPart(service, userEmail, subPart, messageId, attachmentId);
                if (found != null) {
                    return found;
                }
            }
        }

        return null;
    }
}
