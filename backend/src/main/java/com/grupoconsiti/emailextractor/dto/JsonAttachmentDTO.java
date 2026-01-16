package com.grupoconsiti.emailextractor.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO representing a JSON attachment from an email.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JsonAttachmentDTO {

    /**
     * Unique identifier for the attachment (messageId + filename hash)
     */
    private String id;

    /**
     * Email message ID this attachment belongs to
     */
    private String emailId;

    /**
     * Filename of the attachment
     */
    private String filename;

    /**
     * Size of the attachment in bytes
     */
    private Long size;

    /**
     * Content of the JSON file (only included in preview endpoint)
     */
    private String content;

    /**
     * Parsed JSON content as Object (only for preview)
     */
    private Object jsonContent;

    /**
     * Content type of the attachment
     */
    private String contentType;

    /**
     * Indicates if the content is valid JSON
     */
    private Boolean isValidJson;

    /**
     * Error message if JSON parsing failed
     */
    private String parseError;
}
