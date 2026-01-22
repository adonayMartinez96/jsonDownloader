package com.grupoconsiti.emailextractor.service;

import com.grupoconsiti.emailextractor.dto.EmailDTO;
import com.grupoconsiti.emailextractor.dto.JsonAttachmentDTO;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Service interface for email operations.
 */
public interface EmailService {

    /**
     * Retrieves emails with JSON attachments from the IMAP server.
     *
     * @param page Page number (0-based)
     * @param size Number of emails per page
     * @param fromDate Filter emails from this date (optional)
     * @param toDate Filter emails until this date (optional)
     * @return List of emails with JSON attachments
     */
    List<EmailDTO> getEmailsWithJsonAttachments(int page, int size, LocalDate fromDate, LocalDate toDate);

    /**
     * Gets the total count of emails with JSON attachments.
     *
     * @param fromDate Filter emails from this date (optional)
     * @param toDate Filter emails until this date (optional)
     * @return Total count of emails
     */
    long getTotalEmailsCount(LocalDate fromDate, LocalDate toDate);

    /**
     * Retrieves JSON attachments from a specific email.
     *
     * @param emailId Email message ID
     * @return List of JSON attachments
     */
    List<JsonAttachmentDTO> getJsonAttachments(String emailId);

    /**
     * Gets a preview of a specific JSON attachment.
     *
     * @param emailId Email message ID
     * @param attachmentId Attachment ID
     * @return JSON attachment with content
     */
    JsonAttachmentDTO getAttachmentPreview(String emailId, String attachmentId);

    /**
     * Downloads the content of a JSON attachment.
     *
     * @param emailId Email message ID
     * @param attachmentId Attachment ID
     * @return Byte array of the attachment content
     */
    byte[] downloadAttachment(String emailId, String attachmentId);

    /**
     * Tests the connection to the email server.
     *
     * @return true if connection is successful, false otherwise
     */
    boolean testConnection();

    /**
     * Gets attachment by ID across all emails.
     *
     * @param attachmentId Attachment ID
     * @return JSON attachment DTO
     */
    JsonAttachmentDTO getAttachmentById(String attachmentId);
}
