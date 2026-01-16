/**
 * API Client for Email JSON Extractor
 */

const API = {
    baseUrl: '',
    credentials: null,

    /**
     * Initialize API with credentials
     * @param {string} baseUrl - Base URL of the API
     * @param {Object} credentials - Authentication credentials
     */
    init(baseUrl, credentials) {
        this.baseUrl = baseUrl;
        this.credentials = credentials;
        sessionStorage.setItem('apiUrl', baseUrl);
        sessionStorage.setItem('credentials', JSON.stringify(credentials));
    },

    /**
     * Load credentials from session storage
     */
    loadFromSession() {
        const apiUrl = sessionStorage.getItem('apiUrl');
        const credentials = sessionStorage.getItem('credentials');

        if (apiUrl && credentials) {
            this.baseUrl = apiUrl;
            this.credentials = JSON.parse(credentials);
            return true;
        }
        return false;
    },

    /**
     * Clear session
     */
    clearSession() {
        sessionStorage.removeItem('apiUrl');
        sessionStorage.removeItem('credentials');
        this.baseUrl = '';
        this.credentials = null;
    },

    /**
     * Get authentication headers
     * @returns {Object} Headers object
     */
    getHeaders() {
        const headers = {
            'Content-Type': 'application/json',
        };

        if (this.credentials.apiKey) {
            headers['X-API-KEY'] = this.credentials.apiKey;
        } else if (this.credentials.username && this.credentials.password) {
            const base64Credentials = btoa(`${this.credentials.username}:${this.credentials.password}`);
            headers['Authorization'] = `Basic ${base64Credentials}`;
        }

        return headers;
    },

    /**
     * Make a GET request
     * @param {string} endpoint - API endpoint
     * @param {Object} params - Query parameters
     * @returns {Promise} Response data
     */
    async get(endpoint, params = {}) {
        const queryString = new URLSearchParams(params).toString();
        const url = `${this.baseUrl}${endpoint}${queryString ? '?' + queryString : ''}`;

        const response = await fetch(url, {
            method: 'GET',
            headers: this.getHeaders(),
        });

        if (!response.ok) {
            const error = await response.json().catch(() => ({ message: response.statusText }));
            throw new Error(error.message || `HTTP ${response.status}: ${response.statusText}`);
        }

        return response.json();
    },

    /**
     * Make a POST request
     * @param {string} endpoint - API endpoint
     * @param {Object} data - Request body
     * @returns {Promise} Response data
     */
    async post(endpoint, data) {
        const url = `${this.baseUrl}${endpoint}`;

        const response = await fetch(url, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(data),
        });

        if (!response.ok) {
            const error = await response.json().catch(() => ({ message: response.statusText }));
            throw new Error(error.message || `HTTP ${response.status}: ${response.statusText}`);
        }

        return response.json();
    },

    /**
     * Download file (returns blob)
     * @param {string} endpoint - API endpoint
     * @param {Object} data - Request body
     * @returns {Promise<Blob>} File blob
     */
    async downloadFile(endpoint, data) {
        const url = `${this.baseUrl}${endpoint}`;

        const response = await fetch(url, {
            method: 'POST',
            headers: this.getHeaders(),
            body: JSON.stringify(data),
        });

        if (!response.ok) {
            const error = await response.json().catch(() => ({ message: response.statusText }));
            throw new Error(error.message || `HTTP ${response.status}: ${response.statusText}`);
        }

        return response.blob();
    },

    /**
     * Health check
     * @returns {Promise} Health status
     */
    async healthCheck() {
        return this.get('/health');
    },

    /**
     * Get emails with JSON attachments
     * @param {number} page - Page number
     * @param {number} size - Page size
     * @param {string} fromDate - From date (ISO format)
     * @param {string} toDate - To date (ISO format)
     * @returns {Promise} Emails list
     */
    async getEmails(page = 0, size = 20, fromDate = null, toDate = null) {
        const params = { page, size };
        if (fromDate) params.fromDate = fromDate;
        if (toDate) params.toDate = toDate;

        return this.get('/emails', params);
    },

    /**
     * Get attachments from a specific email
     * @param {string} emailId - Email ID
     * @returns {Promise} Attachments list
     */
    async getEmailAttachments(emailId) {
        return this.get(`/emails/${emailId}/attachments`);
    },

    /**
     * Get attachment preview
     * @param {string} emailId - Email ID
     * @param {string} attachmentId - Attachment ID
     * @returns {Promise} Attachment with content
     */
    async getAttachmentPreview(emailId, attachmentId) {
        return this.get(`/emails/${emailId}/attachments/${attachmentId}/preview`);
    },

    /**
     * Download selected attachments as ZIP
     * @param {Array<string>} attachmentIds - Array of attachment IDs
     * @param {string} zipFilename - Custom ZIP filename (optional)
     * @param {boolean} includeManifest - Include manifest file
     * @returns {Promise<Blob>} ZIP file blob
     */
    async downloadAttachments(attachmentIds, zipFilename = null, includeManifest = true) {
        const data = {
            attachmentIds,
            zipFilename,
            includeManifest
        };

        return this.downloadFile('/emails/download', data);
    }
};

// Export for use in other modules
if (typeof module !== 'undefined' && module.exports) {
    module.exports = API;
}
