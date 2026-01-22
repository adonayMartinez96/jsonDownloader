package com.grupoconsiti.emailextractor.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.grupoconsiti.emailextractor.dto.EmailDTO;
import com.grupoconsiti.emailextractor.dto.JsonAttachmentDTO;
import com.grupoconsiti.emailextractor.exception.EmailConnectionException;
import com.grupoconsiti.emailextractor.exception.ResourceNotFoundException;
import jakarta.mail.*;
import jakarta.mail.internet.MimeMultipart;
import jakarta.mail.search.SearchTerm;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Implementation of EmailService for IMAP operations.
 */
@Slf4j
@Service
public class EmailServiceImpl implements EmailService {

    @Value("${email.imap.host}")
    private String imapHost;

    @Value("${email.imap.port}")
    private int imapPort;

    @Value("${email.imap.username}")
    private String username;

    @Value("${email.imap.password}")
    private String password;

    @Value("${email.imap.folder}")
    private String folderName;

    @Value("${email.imap.ssl-enabled}")
    private boolean sslEnabled;

    @Value("${email.imap.connection-timeout}")
    private int connectionTimeout;

    @Value("${email.imap.timeout}")
    private int timeout;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * Creates and configures an IMAP store connection.
     */
    private Store getStore() throws MessagingException {
        Properties properties = new Properties();
        properties.put("mail.store.protocol", "imaps");
        properties.put("mail.imaps.host", imapHost);
        properties.put("mail.imaps.port", imapPort);
        properties.put("mail.imaps.ssl.enable", sslEnabled);
        properties.put("mail.imaps.ssl.trust", "*");
        properties.put("mail.imaps.connectiontimeout", connectionTimeout);
        properties.put("mail.imaps.timeout", timeout);

        Session session = Session.getInstance(properties);
        Store store = session.getStore("imaps");
        store.connect(imapHost, username, password);

        log.debug("Successfully connected to IMAP server: {}", imapHost);
        return store;
    }

    /**
     * Opens a folder from the store.
     */
    private Folder openFolder(Store store, String folderName, int mode) throws MessagingException {
        Folder folder = store.getFolder(folderName);
        if (!folder.exists()) {
            throw new EmailConnectionException("Folder does not exist: " + folderName);
        }
        folder.open(mode);
        return folder;
    }

    @Override
    public List<EmailDTO> getEmailsWithJsonAttachments(int page, int size, LocalDate fromDate, LocalDate toDate) {
        List<EmailDTO> emails = new ArrayList<>();
        Store store = null;
        Folder folder = null;

        try {
            store = getStore();
            folder = openFolder(store, folderName, Folder.READ_ONLY);

            Message[] messages = folder.getMessages();
            log.info("Total messages in folder {}: {}", folderName, messages.length);

            // Filter messages with JSON attachments
            List<Message> messagesWithJson = new ArrayList<>();
            for (Message message : messages) {
                if (hasJsonAttachments(message)) {
                    // Apply date filters if provided
                    if (fromDate != null || toDate != null) {
                        Date messageDate = message.getReceivedDate();
                        if (messageDate != null) {
                            LocalDate msgDate = LocalDateTime.ofInstant(
                                    messageDate.toInstant(), ZoneId.systemDefault()).toLocalDate();

                            if (fromDate != null && msgDate.isBefore(fromDate)) {
                                continue;
                            }
                            if (toDate != null && msgDate.isAfter(toDate)) {
                                continue;
                            }
                        }
                    }
                    messagesWithJson.add(message);
                }
            }

            // Sort by received date (newest first)
            messagesWithJson.sort((m1, m2) -> {
                try {
                    Date d1 = m1.getReceivedDate();
                    Date d2 = m2.getReceivedDate();
                    if (d1 == null || d2 == null) return 0;
                    return d2.compareTo(d1);
                } catch (MessagingException e) {
                    return 0;
                }
            });

            // Apply pagination
            int start = page * size;
            int end = Math.min(start + size, messagesWithJson.size());

            if (start < messagesWithJson.size()) {
                List<Message> pageMessages = messagesWithJson.subList(start, end);

                for (Message message : pageMessages) {
                    EmailDTO emailDTO = convertToEmailDTO(message);
                    emails.add(emailDTO);
                }
            }

            log.info("Retrieved {} emails with JSON attachments (page {}, size {})", emails.size(), page, size);

        } catch (MessagingException e) {
            log.error("Error retrieving emails: {}", e.getMessage(), e);
            throw new EmailConnectionException("Failed to retrieve emails", e);
        } finally {
            closeResources(folder, store);
        }

        return emails;
    }

    @Override
    public long getTotalEmailsCount(LocalDate fromDate, LocalDate toDate) {
        Store store = null;
        Folder folder = null;
        long count = 0;

        try {
            store = getStore();
            folder = openFolder(store, folderName, Folder.READ_ONLY);

            Message[] messages = folder.getMessages();

            for (Message message : messages) {
                if (hasJsonAttachments(message)) {
                    if (fromDate != null || toDate != null) {
                        Date messageDate = message.getReceivedDate();
                        if (messageDate != null) {
                            LocalDate msgDate = LocalDateTime.ofInstant(
                                    messageDate.toInstant(), ZoneId.systemDefault()).toLocalDate();

                            if (fromDate != null && msgDate.isBefore(fromDate)) {
                                continue;
                            }
                            if (toDate != null && msgDate.isAfter(toDate)) {
                                continue;
                            }
                        }
                    }
                    count++;
                }
            }

        } catch (MessagingException e) {
            log.error("Error counting emails: {}", e.getMessage(), e);
            throw new EmailConnectionException("Failed to count emails", e);
        } finally {
            closeResources(folder, store);
        }

        return count;
    }

    @Override
    public List<JsonAttachmentDTO> getJsonAttachments(String emailId) {
        List<JsonAttachmentDTO> attachments = new ArrayList<>();
        Store store = null;
        Folder folder = null;

        try {
            store = getStore();
            folder = openFolder(store, folderName, Folder.READ_ONLY);

            Message message = findMessageById(folder, emailId);
            if (message == null) {
                throw new ResourceNotFoundException("Email not found: " + emailId);
            }

            // Download content immediately to avoid URL encoding issues
            attachments = extractJsonAttachments(message, true);

        } catch (MessagingException | IOException e) {
            log.error("Error retrieving attachments: {}", e.getMessage(), e);
            throw new EmailConnectionException("Failed to retrieve attachments", e);
        } finally {
            closeResources(folder, store);
        }

        return attachments;
    }

    @Override
    public JsonAttachmentDTO getAttachmentPreview(String emailId, String attachmentId) {
        Store store = null;
        Folder folder = null;

        try {
            store = getStore();
            folder = openFolder(store, folderName, Folder.READ_ONLY);

            Message message = findMessageById(folder, emailId);
            if (message == null) {
                throw new ResourceNotFoundException("Email not found: " + emailId);
            }

            List<JsonAttachmentDTO> attachments = extractJsonAttachments(message, true);
            return attachments.stream()
                    .filter(att -> att.getId().equals(attachmentId))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Attachment not found: " + attachmentId));

        } catch (MessagingException | IOException e) {
            log.error("Error retrieving attachment preview: {}", e.getMessage(), e);
            throw new EmailConnectionException("Failed to retrieve attachment preview", e);
        } finally {
            closeResources(folder, store);
        }
    }

    @Override
    public byte[] downloadAttachment(String emailId, String attachmentId) {
        Store store = null;
        Folder folder = null;

        try {
            store = getStore();
            folder = openFolder(store, folderName, Folder.READ_ONLY);

            Message message = findMessageById(folder, emailId);
            if (message == null) {
                throw new ResourceNotFoundException("Email not found: " + emailId);
            }

            List<JsonAttachmentDTO> attachments = extractJsonAttachments(message, true);
            JsonAttachmentDTO attachment = attachments.stream()
                    .filter(att -> att.getId().equals(attachmentId))
                    .findFirst()
                    .orElseThrow(() -> new ResourceNotFoundException("Attachment not found: " + attachmentId));

            return attachment.getContent().getBytes(StandardCharsets.UTF_8);

        } catch (MessagingException | IOException e) {
            log.error("Error downloading attachment: {}", e.getMessage(), e);
            throw new EmailConnectionException("Failed to download attachment", e);
        } finally {
            closeResources(folder, store);
        }
    }

    @Override
    public boolean testConnection() {
        Store store = null;
        try {
            store = getStore();
            return store.isConnected();
        } catch (Exception e) {
            log.error("Connection test failed: {}", e.getMessage());
            return false;
        } finally {
            if (store != null) {
                try {
                    store.close();
                } catch (MessagingException e) {
                    log.error("Error closing store: {}", e.getMessage());
                }
            }
        }
    }

    @Override
    public JsonAttachmentDTO getAttachmentById(String attachmentId) {
        Store store = null;
        Folder folder = null;

        try {
            store = getStore();
            folder = openFolder(store, folderName, Folder.READ_ONLY);

            Message[] messages = folder.getMessages();

            for (Message message : messages) {
                if (hasJsonAttachments(message)) {
                    List<JsonAttachmentDTO> attachments = extractJsonAttachments(message, true);
                    Optional<JsonAttachmentDTO> found = attachments.stream()
                            .filter(att -> att.getId().equals(attachmentId))
                            .findFirst();

                    if (found.isPresent()) {
                        return found.get();
                    }
                }
            }

            throw new ResourceNotFoundException("Attachment not found: " + attachmentId);

        } catch (MessagingException | IOException e) {
            log.error("Error retrieving attachment: {}", e.getMessage(), e);
            throw new EmailConnectionException("Failed to retrieve attachment", e);
        } finally {
            closeResources(folder, store);
        }
    }

    /**
     * Checks if a message has JSON attachments.
     */
    private boolean hasJsonAttachments(Message message) {
        try {
            Object content = message.getContent();
            if (content instanceof MimeMultipart) {
                MimeMultipart multipart = (MimeMultipart) content;
                for (int i = 0; i < multipart.getCount(); i++) {
                    BodyPart bodyPart = multipart.getBodyPart(i);
                    if (Part.ATTACHMENT.equalsIgnoreCase(bodyPart.getDisposition())) {
                        String fileName = bodyPart.getFileName();
                        if (fileName != null && fileName.toLowerCase().endsWith(".json")) {
                            return true;
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Error checking for JSON attachments: {}", e.getMessage());
        }
        return false;
    }

    /**
     * Converts a Message to EmailDTO.
     */
    private EmailDTO convertToEmailDTO(Message message) throws MessagingException {
        String messageId = getMessageId(message);
        Date receivedDate = message.getReceivedDate();
        Date sentDate = message.getSentDate();

        int jsonCount = 0;
        try {
            Object content = message.getContent();
            if (content instanceof MimeMultipart) {
                MimeMultipart multipart = (MimeMultipart) content;
                for (int i = 0; i < multipart.getCount(); i++) {
                    BodyPart bodyPart = multipart.getBodyPart(i);
                    if (Part.ATTACHMENT.equalsIgnoreCase(bodyPart.getDisposition())) {
                        String fileName = bodyPart.getFileName();
                        if (fileName != null && fileName.toLowerCase().endsWith(".json")) {
                            jsonCount++;
                        }
                    }
                }
            }
        } catch (IOException e) {
            log.warn("Error counting JSON attachments: {}", e.getMessage());
        }

        return EmailDTO.builder()
                .id(messageId)
                .subject(message.getSubject())
                .from(message.getFrom() != null && message.getFrom().length > 0
                        ? message.getFrom()[0].toString() : "Unknown")
                .receivedDate(receivedDate != null
                        ? LocalDateTime.ofInstant(receivedDate.toInstant(), ZoneId.systemDefault())
                        : null)
                .sentDate(sentDate != null
                        ? LocalDateTime.ofInstant(sentDate.toInstant(), ZoneId.systemDefault())
                        : null)
                .jsonAttachmentCount(jsonCount)
                .read(message.isSet(Flags.Flag.SEEN))
                .folder(folderName)
                .build();
    }

    /**
     * Extracts JSON attachments from a message.
     */
    private List<JsonAttachmentDTO> extractJsonAttachments(Message message, boolean includeContent)
            throws MessagingException, IOException {
        List<JsonAttachmentDTO> attachments = new ArrayList<>();
        String messageId = getMessageId(message);

        Object content = message.getContent();
        if (content instanceof MimeMultipart) {
            MimeMultipart multipart = (MimeMultipart) content;

            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart bodyPart = multipart.getBodyPart(i);
                if (Part.ATTACHMENT.equalsIgnoreCase(bodyPart.getDisposition())) {
                    String fileName = bodyPart.getFileName();
                    if (fileName != null && fileName.toLowerCase().endsWith(".json")) {
                        String attachmentId = generateAttachmentId(messageId, fileName, i);
                        long size = bodyPart.getSize();

                        JsonAttachmentDTO.JsonAttachmentDTOBuilder builder = JsonAttachmentDTO.builder()
                                .id(attachmentId)
                                .emailId(messageId)
                                .filename(fileName)
                                .size(size)
                                .contentType(bodyPart.getContentType());

                        if (includeContent) {
                            String jsonContent = readAttachmentContent(bodyPart);
                            builder.content(jsonContent);
                            builder.isValidJson(isValidJson(jsonContent));

                            if (builder.build().getIsValidJson()) {
                                try {
                                    Object parsed = objectMapper.readValue(jsonContent, Object.class);
                                    builder.jsonContent(parsed);
                                } catch (Exception e) {
                                    builder.parseError(e.getMessage());
                                }
                            }
                        }

                        attachments.add(builder.build());
                    }
                }
            }
        }

        return attachments;
    }

    /**
     * Reads the content of an attachment.
     */
    private String readAttachmentContent(BodyPart bodyPart) throws IOException, MessagingException {
        InputStream is = bodyPart.getInputStream();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int bytesRead;
        while ((bytesRead = is.read(buffer)) != -1) {
            baos.write(buffer, 0, bytesRead);
        }
        return baos.toString(StandardCharsets.UTF_8);
    }

    /**
     * Validates if a string is valid JSON.
     */
    private boolean isValidJson(String content) {
        try {
            objectMapper.readTree(content);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * Generates a unique attachment ID.
     */
    private String generateAttachmentId(String messageId, String filename, int index) {
        String combined = messageId + "_" + filename + "_" + index;
        return Base64.getEncoder().encodeToString(combined.getBytes(StandardCharsets.UTF_8))
                .replaceAll("[^a-zA-Z0-9]", "");
    }

    /**
     * Gets the message ID from a message.
     */
    private String getMessageId(Message message) throws MessagingException {
        String[] headers = message.getHeader("Message-ID");
        if (headers != null && headers.length > 0) {
            return headers[0].replaceAll("[<>]", "");
        }
        // Fallback to UID or index
        return String.valueOf(message.getMessageNumber());
    }

    /**
     * Finds a message by ID in a folder.
     */
    private Message findMessageById(Folder folder, String emailId) throws MessagingException {
        Message[] messages = folder.getMessages();
        for (Message message : messages) {
            if (getMessageId(message).equals(emailId)) {
                return message;
            }
        }
        return null;
    }

    /**
     * Closes folder and store resources.
     */
    private void closeResources(Folder folder, Store store) {
        try {
            if (folder != null && folder.isOpen()) {
                folder.close(false);
            }
            if (store != null && store.isConnected()) {
                store.close();
            }
        } catch (MessagingException e) {
            log.error("Error closing resources: {}", e.getMessage());
        }
    }
}
