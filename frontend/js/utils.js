/**
 * Utility functions for the Email JSON Extractor application
 */

const Utils = {
    /**
     * Formats a date to a readable string
     * @param {string|Date} date - Date to format
     * @returns {string} Formatted date string
     */
    formatDate(date) {
        if (!date) return 'N/A';
        const d = new Date(date);
        const options = {
            year: 'numeric',
            month: 'short',
            day: 'numeric',
            hour: '2-digit',
            minute: '2-digit'
        };
        return d.toLocaleDateString('es-ES', options);
    },

    /**
     * Formats file size to human readable format
     * @param {number} bytes - Size in bytes
     * @returns {string} Formatted size string
     */
    formatFileSize(bytes) {
        if (!bytes || bytes === 0) return '0 Bytes';
        const k = 1024;
        const sizes = ['Bytes', 'KB', 'MB', 'GB'];
        const i = Math.floor(Math.log(bytes) / Math.log(k));
        return Math.round((bytes / Math.pow(k, i)) * 100) / 100 + ' ' + sizes[i];
    },

    /**
     * Formats JSON for display
     * @param {Object} json - JSON object to format
     * @returns {string} Formatted JSON string
     */
    formatJSON(json) {
        try {
            if (typeof json === 'string') {
                json = JSON.parse(json);
            }
            return JSON.stringify(json, null, 2);
        } catch (e) {
            return json;
        }
    },

    /**
     * Validates JSON string
     * @param {string} str - String to validate
     * @returns {boolean} True if valid JSON
     */
    isValidJSON(str) {
        try {
            JSON.parse(str);
            return true;
        } catch (e) {
            return false;
        }
    },

    /**
     * Debounces a function
     * @param {Function} func - Function to debounce
     * @param {number} wait - Wait time in milliseconds
     * @returns {Function} Debounced function
     */
    debounce(func, wait) {
        let timeout;
        return function executedFunction(...args) {
            const later = () => {
                clearTimeout(timeout);
                func(...args);
            };
            clearTimeout(timeout);
            timeout = setTimeout(later, wait);
        };
    },

    /**
     * Shows a notification message
     * @param {string} message - Message to display
     * @param {string} type - Type of message (success, error)
     */
    showNotification(message, type = 'success') {
        const successEl = document.getElementById('successMessage');
        const errorEl = document.getElementById('errorMessage');
        const successText = document.getElementById('successMessageText');
        const errorText = document.getElementById('errorMessageText');

        if (type === 'success') {
            successText.textContent = message;
            successEl.style.display = 'flex';
            errorEl.style.display = 'none';

            setTimeout(() => {
                successEl.style.display = 'none';
            }, 5000);
        } else {
            errorText.textContent = message;
            errorEl.style.display = 'flex';
            successEl.style.display = 'none';

            setTimeout(() => {
                errorEl.style.display = 'none';
            }, 8000);
        }
    },

    /**
     * Hides all notifications
     */
    hideNotifications() {
        document.getElementById('successMessage').style.display = 'none';
        document.getElementById('errorMessage').style.display = 'none';
    },

    /**
     * Shows loading spinner
     */
    showLoading() {
        document.getElementById('loadingSpinner').style.display = 'block';
        document.getElementById('emailsTableBody').innerHTML = '';
    },

    /**
     * Hides loading spinner
     */
    hideLoading() {
        document.getElementById('loadingSpinner').style.display = 'none';
    },

    /**
     * Truncates text to specified length
     * @param {string} text - Text to truncate
     * @param {number} maxLength - Maximum length
     * @returns {string} Truncated text
     */
    truncate(text, maxLength = 50) {
        if (!text) return '';
        if (text.length <= maxLength) return text;
        return text.substring(0, maxLength) + '...';
    },

    /**
     * Extracts email address from string
     * @param {string} emailStr - Email string (might include name)
     * @returns {string} Clean email address
     */
    extractEmail(emailStr) {
        if (!emailStr) return '';
        const match = emailStr.match(/<(.+?)>/);
        return match ? match[1] : emailStr;
    },

    /**
     * Escapes HTML to prevent XSS
     * @param {string} text - Text to escape
     * @returns {string} Escaped text
     */
    escapeHtml(text) {
        const map = {
            '&': '&amp;',
            '<': '&lt;',
            '>': '&gt;',
            '"': '&quot;',
            "'": '&#039;'
        };
        return text.replace(/[&<>"']/g, m => map[m]);
    },

    /**
     * Downloads a blob as a file
     * @param {Blob} blob - Blob to download
     * @param {string} filename - Filename for download
     */
    downloadBlob(blob, filename) {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.style.display = 'none';
        a.href = url;
        a.download = filename;
        document.body.appendChild(a);
        a.click();
        window.URL.revokeObjectURL(url);
        document.body.removeChild(a);
    },

    /**
     * Gets current timestamp in ISO format
     * @returns {string} ISO timestamp
     */
    getCurrentTimestamp() {
        return new Date().toISOString();
    },

    /**
     * Converts local datetime input to ISO string
     * @param {string} datetimeLocal - Datetime from input field
     * @returns {string} ISO string
     */
    localDateTimeToISO(datetimeLocal) {
        if (!datetimeLocal) return null;
        return new Date(datetimeLocal).toISOString();
    }
};

// Export for use in other modules
if (typeof module !== 'undefined' && module.exports) {
    module.exports = Utils;
}
