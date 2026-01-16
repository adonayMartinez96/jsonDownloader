/**
 * Main application logic for Email JSON Extractor
 */

const App = {
    currentPage: 0,
    pageSize: 20,
    totalPages: 0,
    selectedAttachments: new Set(),
    emailsData: {},
    fromDate: null,
    toDate: null,

    /**
     * Initialize the application
     */
    init() {
        console.log('Initializing Email JSON Extractor...');

        // Check if already logged in
        if (API.loadFromSession()) {
            this.showAppSection();
            this.checkConnection();
            this.loadEmails();
        } else {
            this.showLoginSection();
        }

        this.attachEventListeners();
    },

    /**
     * Attach event listeners
     */
    attachEventListeners() {
        // Login form
        document.getElementById('loginForm').addEventListener('submit', (e) => {
            e.preventDefault();
            this.handleLogin();
        });

        // Logout button
        document.getElementById('logoutBtn').addEventListener('click', () => {
            this.handleLogout();
        });

        // Filters
        document.getElementById('applyFilters').addEventListener('click', () => {
            this.applyFilters();
        });

        document.getElementById('clearFilters').addEventListener('click', () => {
            this.clearFilters();
        });

        // Action buttons
        document.getElementById('selectAllBtn').addEventListener('click', () => {
            this.selectAllAttachments();
        });

        document.getElementById('selectAllCheckbox').addEventListener('change', (e) => {
            this.toggleSelectAll(e.target.checked);
        });

        document.getElementById('downloadBtn').addEventListener('click', () => {
            this.downloadSelected();
        });

        document.getElementById('refreshBtn').addEventListener('click', () => {
            this.loadEmails();
        });

        // Pagination
        document.getElementById('prevPageBtn').addEventListener('click', () => {
            if (this.currentPage > 0) {
                this.currentPage--;
                this.loadEmails();
            }
        });

        document.getElementById('nextPageBtn').addEventListener('click', () => {
            if (this.currentPage < this.totalPages - 1) {
                this.currentPage++;
                this.loadEmails();
            }
        });

        // Preview modal
        document.getElementById('closePreviewModal').addEventListener('click', () => {
            this.closePreviewModal();
        });

        document.getElementById('closePreviewBtn').addEventListener('click', () => {
            this.closePreviewModal();
        });

        // Close modal when clicking outside
        document.getElementById('previewModal').addEventListener('click', (e) => {
            if (e.target.id === 'previewModal') {
                this.closePreviewModal();
            }
        });
    },

    /**
     * Handle login
     */
    async handleLogin() {
        const apiUrl = document.getElementById('apiUrl').value.trim();
        const username = document.getElementById('username').value.trim();
        const password = document.getElementById('password').value.trim();
        const apiKey = document.getElementById('apiKey').value.trim();

        const loginButton = document.getElementById('loginButton');
        const loginError = document.getElementById('loginError');

        loginButton.disabled = true;
        loginButton.textContent = 'Conectando...';
        loginError.style.display = 'none';

        try {
            const credentials = apiKey ? { apiKey } : { username, password };
            API.init(apiUrl, credentials);

            // Test connection
            await API.healthCheck();

            this.showAppSection();
            this.checkConnection();
            this.loadEmails();
        } catch (error) {
            console.error('Login failed:', error);
            loginError.textContent = `Error de autenticación: ${error.message}`;
            loginError.style.display = 'block';
            API.clearSession();
        } finally {
            loginButton.disabled = false;
            loginButton.textContent = 'Iniciar Sesión';
        }
    },

    /**
     * Handle logout
     */
    handleLogout() {
        API.clearSession();
        this.selectedAttachments.clear();
        this.emailsData = {};
        this.showLoginSection();
        this.updateConnectionStatus('checking', 'Desconectado');
    },

    /**
     * Show login section
     */
    showLoginSection() {
        document.getElementById('loginSection').style.display = 'flex';
        document.getElementById('appSection').style.display = 'none';
    },

    /**
     * Show app section
     */
    showAppSection() {
        document.getElementById('loginSection').style.display = 'none';
        document.getElementById('appSection').style.display = 'block';
    },

    /**
     * Check connection status
     */
    async checkConnection() {
        try {
            const response = await API.healthCheck();
            const connected = response.data && response.data.emailConnected;
            this.updateConnectionStatus(
                connected ? 'connected' : 'disconnected',
                connected ? 'Conectado al servidor de correo' : 'Error de conexión con el servidor'
            );
        } catch (error) {
            console.error('Connection check failed:', error);
            this.updateConnectionStatus('disconnected', 'Error de conexión');
        }
    },

    /**
     * Update connection status indicator
     */
    updateConnectionStatus(status, text) {
        const statusEl = document.getElementById('connectionStatus');
        const statusText = document.getElementById('statusText');

        statusEl.className = 'status-indicator';
        statusEl.classList.add(`status-${status}`);
        statusText.textContent = text;
    },

    /**
     * Load emails
     */
    async loadEmails() {
        Utils.showLoading();
        Utils.hideNotifications();

        try {
            const response = await API.getEmails(
                this.currentPage,
                this.pageSize,
                this.fromDate,
                this.toDate
            );

            const emails = response.data || [];
            const total = response.total || 0;

            this.totalPages = Math.ceil(total / this.pageSize);
            this.renderEmails(emails);
            this.updatePagination();

        } catch (error) {
            console.error('Error loading emails:', error);
            Utils.showNotification(`Error al cargar correos: ${error.message}`, 'error');
            document.getElementById('emailsTableBody').innerHTML = this.renderEmptyState();
        } finally {
            Utils.hideLoading();
        }
    },

    /**
     * Render emails table
     */
    renderEmails(emails) {
        const tbody = document.getElementById('emailsTableBody');

        if (emails.length === 0) {
            tbody.innerHTML = this.renderEmptyState();
            return;
        }

        tbody.innerHTML = emails.map(email => `
            <tr data-email-id="${email.id}">
                <td>
                    <input type="checkbox" class="email-checkbox" data-email-id="${email.id}">
                </td>
                <td class="email-date">${Utils.formatDate(email.receivedDate)}</td>
                <td class="email-from">${Utils.escapeHtml(Utils.truncate(email.from, 30))}</td>
                <td class="email-subject">${Utils.escapeHtml(Utils.truncate(email.subject || '(Sin asunto)', 50))}</td>
                <td style="text-align: center;">${email.jsonAttachmentCount || 0}</td>
                <td style="text-align: center;">
                    <button class="btn btn-small btn-outline view-attachments-btn"
                            data-email-id="${email.id}">
                        Ver
                    </button>
                </td>
            </tr>
            <tr id="attachments-row-${email.id}" style="display: none;">
                <td colspan="6" class="attachments-cell">
                    <div class="attachments-list" id="attachments-list-${email.id}">
                        <div class="loading-spinner">
                            <div class="spinner" style="width: 30px; height: 30px;"></div>
                            <p style="font-size: 0.875rem;">Cargando adjuntos...</p>
                        </div>
                    </div>
                </td>
            </tr>
        `).join('');

        // Attach event listeners for view buttons
        document.querySelectorAll('.view-attachments-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const emailId = e.target.dataset.emailId;
                this.toggleAttachments(emailId);
            });
        });

        // Attach event listeners for email checkboxes
        document.querySelectorAll('.email-checkbox').forEach(checkbox => {
            checkbox.addEventListener('change', (e) => {
                const emailId = e.target.dataset.emailId;
                this.toggleEmailSelection(emailId, e.target.checked);
            });
        });
    },

    /**
     * Render empty state
     */
    renderEmptyState() {
        return `
            <tr>
                <td colspan="6">
                    <div class="empty-state">
                        <svg xmlns="http://www.w3.org/2000/svg" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M20 13V6a2 2 0 00-2-2H6a2 2 0 00-2 2v7m16 0v5a2 2 0 01-2 2H6a2 2 0 01-2-2v-5m16 0h-2.586a1 1 0 00-.707.293l-2.414 2.414a1 1 0 01-.707.293h-3.172a1 1 0 01-.707-.293l-2.414-2.414A1 1 0 006.586 13H4" />
                        </svg>
                        <h3>No se encontraron correos</h3>
                        <p>No hay correos con archivos JSON adjuntos</p>
                    </div>
                </td>
            </tr>
        `;
    },

    /**
     * Toggle attachments view
     */
    async toggleAttachments(emailId) {
        const row = document.getElementById(`attachments-row-${emailId}`);
        const isVisible = row.style.display !== 'none';

        if (isVisible) {
            row.style.display = 'none';
            return;
        }

        row.style.display = 'table-row';

        // Load attachments if not already loaded
        if (!this.emailsData[emailId]) {
            try {
                const response = await API.getEmailAttachments(emailId);
                const attachments = response.data || [];
                this.emailsData[emailId] = attachments;
                this.renderAttachments(emailId, attachments);
            } catch (error) {
                console.error('Error loading attachments:', error);
                document.getElementById(`attachments-list-${emailId}`).innerHTML = `
                    <div class="error-message">Error al cargar adjuntos: ${error.message}</div>
                `;
            }
        } else {
            this.renderAttachments(emailId, this.emailsData[emailId]);
        }
    },

    /**
     * Render attachments list
     */
    renderAttachments(emailId, attachments) {
        const container = document.getElementById(`attachments-list-${emailId}`);

        if (attachments.length === 0) {
            container.innerHTML = '<p style="text-align: center; color: var(--text-secondary);">No hay adjuntos JSON</p>';
            return;
        }

        container.innerHTML = attachments.map(att => `
            <div class="attachment-item">
                <div class="attachment-info">
                    <input type="checkbox" class="attachment-checkbox"
                           data-attachment-id="${att.id}"
                           ${this.selectedAttachments.has(att.id) ? 'checked' : ''}>
                    <div>
                        <div class="attachment-name">${Utils.escapeHtml(att.filename)}</div>
                        <div class="attachment-size">${Utils.formatFileSize(att.size)}</div>
                    </div>
                </div>
                <div class="attachment-actions">
                    <button class="btn btn-small btn-outline preview-btn"
                            data-email-id="${emailId}"
                            data-attachment-id="${att.id}">
                        Vista Previa
                    </button>
                </div>
            </div>
        `).join('');

        // Attach event listeners
        container.querySelectorAll('.attachment-checkbox').forEach(checkbox => {
            checkbox.addEventListener('change', (e) => {
                const attachmentId = e.target.dataset.attachmentId;
                if (e.target.checked) {
                    this.selectedAttachments.add(attachmentId);
                } else {
                    this.selectedAttachments.delete(attachmentId);
                }
                this.updateSelectionCounter();
            });
        });

        container.querySelectorAll('.preview-btn').forEach(btn => {
            btn.addEventListener('click', (e) => {
                const emailId = e.target.dataset.emailId;
                const attachmentId = e.target.dataset.attachmentId;
                this.showPreview(emailId, attachmentId);
            });
        });
    },

    /**
     * Toggle email selection (all attachments)
     */
    toggleEmailSelection(emailId, checked) {
        const attachments = this.emailsData[emailId];
        if (!attachments) return;

        attachments.forEach(att => {
            if (checked) {
                this.selectedAttachments.add(att.id);
            } else {
                this.selectedAttachments.delete(att.id);
            }
        });

        // Update checkboxes if attachments are visible
        const container = document.getElementById(`attachments-list-${emailId}`);
        if (container) {
            container.querySelectorAll('.attachment-checkbox').forEach(checkbox => {
                checkbox.checked = checked;
            });
        }

        this.updateSelectionCounter();
    },

    /**
     * Select all attachments
     */
    selectAllAttachments() {
        Object.values(this.emailsData).forEach(attachments => {
            attachments.forEach(att => {
                this.selectedAttachments.add(att.id);
            });
        });

        // Update all checkboxes
        document.querySelectorAll('.attachment-checkbox').forEach(checkbox => {
            checkbox.checked = true;
        });

        this.updateSelectionCounter();
    },

    /**
     * Toggle select all (visible items)
     */
    toggleSelectAll(checked) {
        document.querySelectorAll('.attachment-checkbox').forEach(checkbox => {
            checkbox.checked = checked;
            const attachmentId = checkbox.dataset.attachmentId;
            if (checked) {
                this.selectedAttachments.add(attachmentId);
            } else {
                this.selectedAttachments.delete(attachmentId);
            }
        });

        this.updateSelectionCounter();
    },

    /**
     * Update selection counter
     */
    updateSelectionCounter() {
        const count = this.selectedAttachments.size;
        document.getElementById('selectionCounter').textContent =
            `${count} archivo${count !== 1 ? 's' : ''} seleccionado${count !== 1 ? 's' : ''}`;

        document.getElementById('downloadBtn').disabled = count === 0;
    },

    /**
     * Download selected attachments
     */
    async downloadSelected() {
        if (this.selectedAttachments.size === 0) {
            Utils.showNotification('No hay archivos seleccionados', 'error');
            return;
        }

        const attachmentIds = Array.from(this.selectedAttachments);

        Utils.showNotification('Generando archivo ZIP...', 'success');

        try {
            const blob = await API.downloadAttachments(attachmentIds);
            const filename = `json-attachments-${new Date().toISOString().slice(0, 10)}.zip`;
            Utils.downloadBlob(blob, filename);
            Utils.showNotification(`Descarga completada: ${filename}`, 'success');
        } catch (error) {
            console.error('Download error:', error);
            Utils.showNotification(`Error al descargar: ${error.message}`, 'error');
        }
    },

    /**
     * Show preview modal
     */
    async showPreview(emailId, attachmentId) {
        const modal = document.getElementById('previewModal');
        const loading = document.getElementById('previewLoading');
        const content = document.getElementById('previewContent');
        const error = document.getElementById('previewError');

        modal.style.display = 'flex';
        loading.style.display = 'block';
        content.style.display = 'none';
        error.style.display = 'none';

        try {
            const response = await API.getAttachmentPreview(emailId, attachmentId);
            const attachment = response.data;

            document.getElementById('previewModalTitle').textContent =
                `Vista Previa: ${attachment.filename}`;

            if (attachment.content) {
                content.textContent = Utils.formatJSON(attachment.content);
                content.style.display = 'block';
            } else {
                error.textContent = 'No se pudo cargar el contenido';
                error.style.display = 'block';
            }
        } catch (err) {
            console.error('Preview error:', err);
            error.textContent = `Error: ${err.message}`;
            error.style.display = 'block';
        } finally {
            loading.style.display = 'none';
        }
    },

    /**
     * Close preview modal
     */
    closePreviewModal() {
        document.getElementById('previewModal').style.display = 'none';
    },

    /**
     * Apply filters
     */
    applyFilters() {
        const fromDateInput = document.getElementById('fromDate').value;
        const toDateInput = document.getElementById('toDate').value;

        this.fromDate = fromDateInput ? new Date(fromDateInput).toISOString() : null;
        this.toDate = toDateInput ? new Date(toDateInput).toISOString() : null;

        this.currentPage = 0;
        this.loadEmails();
    },

    /**
     * Clear filters
     */
    clearFilters() {
        document.getElementById('fromDate').value = '';
        document.getElementById('toDate').value = '';
        this.fromDate = null;
        this.toDate = null;
        this.currentPage = 0;
        this.loadEmails();
    },

    /**
     * Update pagination controls
     */
    updatePagination() {
        const prevBtn = document.getElementById('prevPageBtn');
        const nextBtn = document.getElementById('nextPageBtn');
        const pageInfo = document.getElementById('pageInfo');

        prevBtn.disabled = this.currentPage === 0;
        nextBtn.disabled = this.currentPage >= this.totalPages - 1 || this.totalPages === 0;

        pageInfo.textContent = this.totalPages > 0
            ? `Página ${this.currentPage + 1} de ${this.totalPages}`
            : 'Sin resultados';
    }
};

// Initialize app when DOM is ready
document.addEventListener('DOMContentLoaded', () => {
    App.init();
});
