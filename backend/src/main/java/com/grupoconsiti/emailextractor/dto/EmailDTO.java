package com.grupoconsiti.emailextractor.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO representing an email with JSON attachments.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class EmailDTO {

    /**
     * Unique message ID from the email server
     */
    private String id;

    /**
     * Email subject
     */
    private String subject;

    /**
     * Sender email address
     */
    private String from;

    /**
     * Recipient email addresses
     */
    private List<String> to;

    /**
     * Email received date
     */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime receivedDate;

    /**
     * Email sent date
     */
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime sentDate;

    /**
     * Number of JSON attachments in this email
     */
    private Integer jsonAttachmentCount;

    /**
     * List of JSON attachments (only populated when requested)
     */
    private List<JsonAttachmentDTO> attachments;

    /**
     * Indicates if the email has been read
     */
    private Boolean read;

    /**
     * Email folder/mailbox name
     */
    private String folder;

    /**
     * Email body preview (first 200 characters)
     */
    private String bodyPreview;
}
