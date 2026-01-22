package com.grupoconsiti.emailextractor.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * DTO for requesting download of JSON attachments.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DownloadRequestDTO {

    /**
     * List of attachment IDs to download
     */
    @NotEmpty(message = "Attachment IDs list cannot be empty")
    private List<String> attachmentIds;

    /**
     * Optional: Full attachment objects with content (avoids re-downloading)
     */
    private List<JsonAttachmentDTO> attachments;

    /**
     * Optional: Custom ZIP filename (without extension)
     */
    private String zipFilename;

    /**
     * Optional: Include manifest file with metadata
     */
    @Builder.Default
    private Boolean includeManifest = true;
}
