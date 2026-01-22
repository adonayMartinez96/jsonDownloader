package com.grupoconsiti.emailextractor.service;

import com.grupoconsiti.emailextractor.dto.JsonAttachmentDTO;

import java.util.List;

/**
 * Service interface for ZIP file operations.
 */
public interface ZipService {

    /**
     * Creates a ZIP file containing the specified JSON attachments.
     *
     * @param attachmentIds List of attachment IDs to include
     * @param zipFilename Custom filename for the ZIP (optional)
     * @param includeManifest Whether to include a manifest.json file
     * @return Byte array of the ZIP file
     */
    byte[] createZipFromAttachments(List<String> attachmentIds, String zipFilename, boolean includeManifest);

    /**
     * Creates a ZIP file from attachment objects (content already loaded).
     * This is faster as it avoids re-downloading attachments.
     *
     * @param attachments List of attachment objects with content
     * @param zipFilename Custom filename for the ZIP (optional)
     * @param includeManifest Whether to include a manifest.json file
     * @return Byte array of the ZIP file
     */
    byte[] createZipFromAttachmentObjects(List<JsonAttachmentDTO> attachments, String zipFilename, boolean includeManifest);
}
