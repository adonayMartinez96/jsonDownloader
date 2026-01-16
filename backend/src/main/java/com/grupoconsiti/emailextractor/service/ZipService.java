package com.grupoconsiti.emailextractor.service;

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
}
