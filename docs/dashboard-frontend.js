// dashboard.js - Frontend Dashboard con fetch() y WebSocket
class TicketeroDashboard {
    constructor() {
        this.apiBaseUrl = '/api/admin';
        this.websocket = null;
        this.reconnectAttempts = 0;
        this.maxReconnectAttempts = 5;
        this.reconnectDelay = 1000;
        
        this.init();
    }
    
    async init() {
        await this.loadInitialData();
        this.setupWebSocket();
        this.setupEventListeners();
        this.startPeriodicUpdates();
    }
    
    // Cargar datos iniciales con fetch()
    async loadInitialData() {
        try {
            showLoading(true);
            
            // Cargar datos en paralelo
            const [dashboard, queues, executives] = await Promise.all([
                this.fetchDashboardSummary(),
                this.fetchQueuesStatus(),
                this.fetchExecutivesStatus()
            ]);
            
            this.updateDashboardUI(dashboard);
            this.updateQueuesUI(queues);
            this.updateExecutivesUI(executives);
            
        } catch (error) {
            console.error('Error loading initial data:', error);
            this.showError('Error cargando datos del dashboard');
        } finally {
            showLoading(false);
        }
    }
    
    // Fetch Dashboard Summary
    async fetchDashboardSummary() {
        const response = await fetch(`${this.apiBaseUrl}/dashboard`, {
            method: 'GET',
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${getAuthToken()}`
            }
        });
        
        if (!response.ok) {
            throw new Error(`HTTP ${response.status}: ${response.statusText}`);
        }
        
        return await response.json();
    }
    
    // Fetch Queues Status
    async fetchQueuesStatus() {
        const response = await fetch(`${this.apiBaseUrl}/queues`, {
            method: 'GET',
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${getAuthToken()}`
            }
        });
        
        if (!response.ok) {
            throw new Error(`HTTP ${response.status}: ${response.statusText}`);
        }
        
        return await response.json();
    }
    
    // Fetch Executives Status
    async fetchExecutivesStatus() {
        const response = await fetch(`${this.apiBaseUrl}/executives`, {
            method: 'GET',
            headers: {
                'Content-Type': 'application/json',
                'Authorization': `Bearer ${getAuthToken()}`
            }
        });
        
        if (!response.ok) {
            throw new Error(`HTTP ${response.status}: ${response.statusText}`);
        }
        
        return await response.json();
    }
    
    // Update Executive Status
    async updateExecutiveStatus(executiveId, newStatus, reason = '') {
        try {
            const response = await fetch(`${this.apiBaseUrl}/executives/${executiveId}/status`, {
                method: 'PUT',
                headers: {
                    'Content-Type': 'application/json',
                    'Authorization': `Bearer ${getAuthToken()}`
                },
                body: JSON.stringify({
                    status: newStatus,
                    reason: reason
                })
            });
            
            if (!response.ok) {
                throw new Error(`HTTP ${response.status}: ${response.statusText}`);
            }
            
            this.showSuccess(`Estado del ejecutivo actualizado a ${newStatus}`);
            
        } catch (error) {
            console.error('Error updating executive status:', error);
            this.showError('Error actualizando estado del ejecutivo');
        }
    }
    
    // WebSocket Setup para actualizaciones en tiempo real
    setupWebSocket() {
        const wsProtocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
        const wsUrl = `${wsProtocol}//${window.location.host}/ws/dashboard`;
        
        this.websocket = new WebSocket(wsUrl);
        
        this.websocket.onopen = () => {
            console.log('WebSocket connected');
            this.reconnectAttempts = 0;
            this.showConnectionStatus(true);
        };
        
        this.websocket.onmessage = (event) => {
            try {
                const data = JSON.parse(event.data);
                this.handleWebSocketMessage(data);
            } catch (error) {
                console.error('Error parsing WebSocket message:', error);
            }
        };
        
        this.websocket.onclose = () => {
            console.log('WebSocket disconnected');
            this.showConnectionStatus(false);
            this.attemptReconnect();
        };
        
        this.websocket.onerror = (error) => {
            console.error('WebSocket error:', error);
            this.showConnectionStatus(false);
        };
    }
    
    // Manejar mensajes WebSocket
    handleWebSocketMessage(data) {
        switch (data.type) {
            case 'DASHBOARD_UPDATE':
                this.updateDashboardUI(data.data);
                break;
                
            case 'QUEUE_UPDATE':
                this.updateQueueUI(data.data);
                break;
                
            case 'EXECUTIVE_UPDATE':
                this.updateExecutiveUI(data.data);
                break;
                
            case 'ALERT':
                this.showAlert(data.data);
                break;
                
            default:
                console.log('Unknown WebSocket message type:', data.type);
        }
    }
    
    // Reconexión automática WebSocket
    attemptReconnect() {
        if (this.reconnectAttempts < this.maxReconnectAttempts) {
            this.reconnectAttempts++;
            const delay = this.reconnectDelay * Math.pow(2, this.reconnectAttempts - 1);
            
            console.log(`Attempting to reconnect in ${delay}ms (attempt ${this.reconnectAttempts})`);
            
            setTimeout(() => {
                this.setupWebSocket();
            }, delay);
        } else {
            console.error('Max reconnection attempts reached');
            this.showError('Conexión perdida. Recarga la página para reconectar.');
        }
    }
    
    // Actualizar UI del Dashboard
    updateDashboardUI(data) {
        // Actualizar contadores principales
        document.getElementById('total-active').textContent = data.totalActive || 0;
        document.getElementById('total-waiting').textContent = data.byStatus?.EN_ESPERA || 0;
        document.getElementById('total-in-progress').textContent = data.byStatus?.ATENDIENDO || 0;
        document.getElementById('total-completed').textContent = data.byStatus?.COMPLETADO || 0;
        
        // Actualizar timestamp
        document.getElementById('last-update').textContent = 
            new Date(data.timestamp).toLocaleTimeString();
    }
    
    // Actualizar UI de Colas
    updateQueuesUI(queues) {
        const container = document.getElementById('queues-container');
        container.innerHTML = '';
        
        queues.forEach(queue => {
            const queueCard = this.createQueueCard(queue);
            container.appendChild(queueCard);
        });
    }
    
    // Crear tarjeta de cola
    createQueueCard(queue) {
        const card = document.createElement('div');
        card.className = `queue-card ${queue.status?.toLowerCase() || 'normal'}`;
        card.innerHTML = `
            <div class="queue-header">
                <h3>${queue.displayName || queue.queueType}</h3>
                <span class="queue-status ${queue.status?.toLowerCase() || 'normal'}">
                    ${queue.status || 'NORMAL'}
                </span>
            </div>
            <div class="queue-metrics">
                <div class="metric">
                    <span class="metric-value">${queue.waiting || 0}</span>
                    <span class="metric-label">En Espera</span>
                </div>
                <div class="metric">
                    <span class="metric-value">${queue.inProgress || 0}</span>
                    <span class="metric-label">Atendiendo</span>
                </div>
                <div class="metric">
                    <span class="metric-value">${queue.averageWaitMinutes || 0}min</span>
                    <span class="metric-label">Tiempo Promedio</span>
                </div>
            </div>
        `;
        
        return card;
    }
    
    // Actualizar UI de Ejecutivos
    updateExecutivesUI(executives) {
        const container = document.getElementById('executives-container');
        container.innerHTML = '';
        
        executives.forEach(executive => {
            const executiveCard = this.createExecutiveCard(executive);
            container.appendChild(executiveCard);
        });
    }
    
    // Crear tarjeta de ejecutivo
    createExecutiveCard(executive) {
        const card = document.createElement('div');
        card.className = `executive-card ${executive.status?.toLowerCase() || 'available'}`;
        card.innerHTML = `
            <div class="executive-header">
                <h4>${executive.name}</h4>
                <span class="executive-status ${executive.status?.toLowerCase() || 'available'}">
                    ${executive.status || 'AVAILABLE'}
                </span>
            </div>
            <div class="executive-details">
                <p><strong>Módulo:</strong> ${executive.moduleNumber || 'N/A'}</p>
                <p><strong>Ticket Actual:</strong> ${executive.currentTicket || 'Ninguno'}</p>
                <p><strong>Tickets Hoy:</strong> ${executive.assignedTicketsToday || 0}</p>
                <p><strong>Colas:</strong> ${executive.queueTypes?.join(', ') || 'N/A'}</p>
            </div>
            <div class="executive-actions">
                <button onclick="dashboard.changeExecutiveStatus('${executive.id}', 'AVAILABLE')" 
                        ${executive.status === 'AVAILABLE' ? 'disabled' : ''}>
                    Disponible
                </button>
                <button onclick="dashboard.changeExecutiveStatus('${executive.id}', 'OFFLINE')"
                        ${executive.status === 'OFFLINE' ? 'disabled' : ''}>
                    Desconectar
                </button>
            </div>
        `;
        
        return card;
    }
    
    // Cambiar estado de ejecutivo
    async changeExecutiveStatus(executiveId, newStatus) {
        const reason = newStatus === 'OFFLINE' ? 
            prompt('Razón para desconectar:') : '';
            
        if (newStatus === 'OFFLINE' && !reason) {
            return; // Usuario canceló
        }
        
        await this.updateExecutiveStatus(executiveId, newStatus, reason);
    }
    
    // Mostrar alertas
    showAlert(alert) {
        const alertsContainer = document.getElementById('alerts-container');
        const alertElement = document.createElement('div');
        alertElement.className = `alert alert-${alert.severity?.toLowerCase() || 'info'}`;
        alertElement.innerHTML = `
            <div class="alert-content">
                <strong>${alert.alertType}:</strong> ${alert.message}
                <button class="alert-close" onclick="this.parentElement.parentElement.remove()">×</button>
            </div>
        `;
        
        alertsContainer.appendChild(alertElement);
        
        // Auto-remove after 10 seconds
        setTimeout(() => {
            if (alertElement.parentElement) {
                alertElement.remove();
            }
        }, 10000);
    }
    
    // Event Listeners
    setupEventListeners() {
        // Refresh button
        document.getElementById('refresh-btn')?.addEventListener('click', () => {
            this.loadInitialData();
        });
        
        // Auto-refresh toggle
        document.getElementById('auto-refresh-toggle')?.addEventListener('change', (e) => {
            if (e.target.checked) {
                this.startPeriodicUpdates();
            } else {
                this.stopPeriodicUpdates();
            }
        });
    }
    
    // Actualizaciones periódicas (fallback si WebSocket falla)
    startPeriodicUpdates() {
        this.periodicUpdateInterval = setInterval(() => {
            if (!this.websocket || this.websocket.readyState !== WebSocket.OPEN) {
                this.loadInitialData();
            }
        }, 30000); // 30 segundos
    }
    
    stopPeriodicUpdates() {
        if (this.periodicUpdateInterval) {
            clearInterval(this.periodicUpdateInterval);
        }
    }
    
    // Utility methods
    showLoading(show) {
        const loader = document.getElementById('loading-spinner');
        if (loader) {
            loader.style.display = show ? 'block' : 'none';
        }
    }
    
    showConnectionStatus(connected) {
        const indicator = document.getElementById('connection-indicator');
        if (indicator) {
            indicator.className = connected ? 'connected' : 'disconnected';
            indicator.title = connected ? 'Conectado' : 'Desconectado';
        }
    }
    
    showSuccess(message) {
        this.showToast(message, 'success');
    }
    
    showError(message) {
        this.showToast(message, 'error');
    }
    
    showToast(message, type) {
        const toast = document.createElement('div');
        toast.className = `toast toast-${type}`;
        toast.textContent = message;
        
        document.body.appendChild(toast);
        
        setTimeout(() => {
            toast.classList.add('show');
        }, 100);
        
        setTimeout(() => {
            toast.classList.remove('show');
            setTimeout(() => toast.remove(), 300);
        }, 3000);
    }
}

// Utility functions
function getAuthToken() {
    return localStorage.getItem('auth_token') || sessionStorage.getItem('auth_token');
}

// Initialize dashboard when DOM is loaded
document.addEventListener('DOMContentLoaded', () => {
    window.dashboard = new TicketeroDashboard();
});

// Handle page visibility changes
document.addEventListener('visibilitychange', () => {
    if (document.hidden) {
        // Page is hidden, pause updates
        if (window.dashboard) {
            window.dashboard.stopPeriodicUpdates();
        }
    } else {
        // Page is visible, resume updates
        if (window.dashboard) {
            window.dashboard.loadInitialData();
            window.dashboard.startPeriodicUpdates();
        }
    }
});