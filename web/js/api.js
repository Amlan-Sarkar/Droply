/**
 * Droply Client API & Event Stream Manager
 * Local FastAPI HTTP & SSE client for the desktop interface
 */

class DroplyAPI {
  constructor() {
    let origin = window.location.origin;
    if (!origin || origin === 'null' || origin.startsWith('file:') || origin === 'undefined') {
      origin = 'http://127.0.0.1:8765';
    }
    this.baseUrl = origin;
    this.authToken = window.__DROPLY_AUTH_TOKEN__ || (document.querySelector('meta[name="droply-auth"]')?.content) || '';
    this.eventSource = null;
    this.listeners = {};
    this.initEventStream();
  }

  // ---------------- EVENT DISPATCHER ----------------
  on(event, callback) {
    if (!this.listeners[event]) this.listeners[event] = [];
    this.listeners[event].push(callback);
  }

  emit(event, data) {
    if (this.listeners[event]) {
      this.listeners[event].forEach(cb => {
        try { cb(data); } catch (e) { console.error("Listener error:", e); }
      });
    }
  }

  // ---------------- EVENT STREAM (SSE) ----------------
  async ensureAuthToken() {
    if (!this.authToken) {
      this.authToken = window.__DROPLY_AUTH_TOKEN__ || (document.querySelector('meta[name="droply-auth"]')?.content) || '';
      if (!this.authToken) {
        try {
          const resp = await fetch(`${this.baseUrl}/api/auth/token`);
          if (resp.ok) {
            const data = await resp.json();
            if (data && data.token) {
              this.authToken = data.token;
              window.__DROPLY_AUTH_TOKEN__ = this.authToken;
            }
          }
        } catch (e) {}
      }
    }
    return this.authToken;
  }

  async initEventStream() {
    if (this.eventSource) {
      try { this.eventSource.close(); } catch (e) {}
      this.eventSource = null;
    }

    await this.ensureAuthToken();

    const tokenQuery = this.authToken ? `?token=${encodeURIComponent(this.authToken)}` : '';
    const sseUrl = `${this.baseUrl}/api/events/stream${tokenQuery}`;

    try {
      this.eventSource = new EventSource(sseUrl);

      this.eventSource.onopen = () => {
        this.emit("sse_connected");
        this.emit("ws_connected");
      };

      this.eventSource.onmessage = (event) => {
        try {
          if (!event.data) return;
          const payload = JSON.parse(event.data);
          if (payload && payload.event) {
            this.emit(payload.event, payload);
            this.emit("any_event", payload);
          }
        } catch (e) {
          console.error("SSE Parse error:", e);
        }
      };

      this.eventSource.onerror = () => {
        // EventSource will automatically retry with backoff.
        // If connection closed completely (e.g. 401 token issue), refresh token and retry.
        if (this.eventSource && this.eventSource.readyState === EventSource.CLOSED) {
          setTimeout(async () => {
            this.authToken = '';
            await this.ensureAuthToken();
            this.initEventStream();
          }, 2000);
        }
      };
    } catch (e) {
      setTimeout(() => this.initEventStream(), 2000);
    }
  }

  // ---------------- REST APIS ----------------
  async request(endpoint, options = {}, retries = 1) {
    if (!this.authToken) {
      this.authToken = window.__DROPLY_AUTH_TOKEN__ || (document.querySelector('meta[name="droply-auth"]')?.content) || '';
      if (!this.authToken && !endpoint.includes('/api/auth/token')) {
        try {
          const tResp = await fetch(`${this.baseUrl}/api/auth/token`);
          if (tResp.ok) {
            const tData = await tResp.json();
            if (tData.token) {
              this.authToken = tData.token;
              window.__DROPLY_AUTH_TOKEN__ = this.authToken;
            }
          }
        } catch (e) {}
      }
    }
    const url = `${this.baseUrl}${endpoint}`;
    const headers = {
      'Content-Type': 'application/json',
      ...(this.authToken ? { 'X-Auth-Token': this.authToken } : {}),
      ...(options.headers || {})
    };
    let resp;
    try {
      resp = await fetch(url, { ...options, headers });
    } catch (netErr) {
      if (retries > 0) {
        await new Promise(r => setTimeout(r, 350));
        return this.request(endpoint, options, retries - 1);
      }
      const err = new Error(`Cannot connect to Droply backend engine at ${this.baseUrl}`);
      err.data = {
        error_friendly: 'Cannot connect to Droply backend server.',
        error_technical: `Network request to ${url} failed (${netErr.message}). Ensure Droply.exe is currently running.`
      };
      throw err;
    }

    if (resp.status === 401 && retries > 0) {
      try {
        const tResp = await fetch(`${this.baseUrl}/api/auth/token`);
        if (tResp.ok) {
          const tData = await tResp.json();
          if (tData.token) {
            this.authToken = tData.token;
            window.__DROPLY_AUTH_TOKEN__ = this.authToken;
            return this.request(endpoint, options, retries - 1);
          }
        }
      } catch (e) {}
    }

    const data = await resp.json().catch(() => ({}));
    if (!resp.ok) {
      const err = new Error(data.detail || data.error_friendly || 'API Request failed');
      err.data = data;
      err.status = resp.status;
      throw err;
    }
    return data;
  }

  async detectPlatform(url) {
    return this.request('/api/detect-platform', {
      method: 'POST',
      body: JSON.stringify({ url })
    });
  }

  async analyzeUrl(url) {
    return this.request('/api/analyze', {
      method: 'POST',
      body: JSON.stringify({ url })
    });
  }

  async startDownload(payload) {
    return this.request('/api/download', {
      method: 'POST',
      body: JSON.stringify(payload)
    });
  }

  async batchParse(text) {
    return this.request('/api/batch/parse', {
      method: 'POST',
      body: JSON.stringify({ text })
    });
  }

  async batchEnqueue(payload) {
    return this.request('/api/batch/enqueue', {
      method: 'POST',
      body: JSON.stringify(payload)
    });
  }

  async getTasks() {
    return this.request('/api/tasks');
  }

  async cancelTask(taskId) {
    return this.request(`/api/tasks/${taskId}/cancel`, { method: 'POST' });
  }

  async pauseTask(taskId) {
    return this.request(`/api/tasks/${taskId}/pause`, { method: 'POST' });
  }

  async resumeTask(taskId) {
    return this.request(`/api/tasks/${taskId}/resume`, { method: 'POST' });
  }

  async retryTask(taskId) {
    return this.request(`/api/tasks/${taskId}/retry`, { method: 'POST' });
  }

  async removeTask(taskId) {
    return this.request(`/api/tasks/${taskId}`, { method: 'DELETE' });
  }

  async clearFinishedTasks() {
    const res = await this.request('/api/tasks/clear-finished', { method: 'POST' });
    this.emit('queue_cleared', { cleared_count: 0 });
    return res;
  }

  async getHistory() {
    return this.request('/api/history');
  }

  async deleteHistoryItem(id, deleteFile = false) {
    return this.request(`/api/history/${id}?delete_file=${deleteFile}`, { method: 'DELETE' });
  }

  async clearHistory() {
    return this.request('/api/history/clear', { method: 'POST' });
  }

  async getSettings() {
    return this.request('/api/settings');
  }

  async updateSettings(settings) {
    return this.request('/api/settings', {
      method: 'POST',
      body: JSON.stringify({ settings })
    });
  }

  async browseFolder() {
    return this.request('/api/browse-folder', { method: 'POST' });
  }

  async browseCookieFile() {
    return this.request('/api/browse-cookie-file', { method: 'POST' });
  }

  async getAvailableBrowsers() {
    return this.request('/api/auth/browsers');
  }

  async uploadCookies(content) {
    return this.request('/api/auth/cookies/upload', {
      method: 'POST',
      body: JSON.stringify({ content })
    });
  }

  async deleteCookies() {
    return this.request('/api/auth/cookies', {
      method: 'DELETE'
    });
  }

  async getEngineChannel() {
    return this.request('/api/system/engine-channel');
  }

  async setEngineChannel(channel) {
    return this.request('/api/system/engine-channel', {
      method: 'POST',
      body: JSON.stringify({ channel })
    });
  }

  async installFfmpeg() {
    return this.request('/api/system/install-ffmpeg', {
      method: 'POST'
    });
  }

  async getLibraryFiles() {
    return this.request('/api/library/files');
  }

  async deleteLibraryFile(filePath) {
    return this.request(`/api/library/file?path=${encodeURIComponent(filePath)}`, {
      method: 'DELETE'
    });
  }

  async deleteLibraryFilesBulk(paths) {
    return this.request('/api/library/files/delete', {
      method: 'POST',
      body: JSON.stringify({ paths })
    });
  }

  async openFolder(path = null) {
    return this.request('/api/open-folder', {
      method: 'POST',
      body: JSON.stringify({ path })
    });
  }

  async revealFile(filePath, taskId = null) {
    return this.request('/api/reveal-file', {
      method: 'POST',
      body: JSON.stringify({ file_path: filePath || '', task_id: taskId || null })
    });
  }

  async openFile(filePath, taskId = null) {
    return this.request('/api/open-file', {
      method: 'POST',
      body: JSON.stringify({ file_path: filePath || '', task_id: taskId || null })
    });
  }

  async getClipboard() {
    return this.request('/api/system/clipboard');
  }

  async checkUpdates() {
    return this.request('/api/system/check-updates');
  }

  async updateYtdlpCore(channel = null) {
    const qs = channel ? `?channel=${encodeURIComponent(channel)}` : '';
    return this.request(`/api/system/update-ytdlp${qs}`, { method: 'POST' });
  }

  async getSystemStatus() {
    return this.request('/api/system/status');
  }

  async downloadInstaller(url, size = 0) {
    return this.request('/api/system/download-installer', {
      method: 'POST',
      body: JSON.stringify({ url, size })
    });
  }

  async getInstallerDownloadStatus() {
    return this.request('/api/system/download-installer-status');
  }

  async cancelInstallerDownload() {
    return this.request('/api/system/cancel-installer-download', {
      method: 'POST'
    });
  }

  async installAndRestart() {
    return this.request('/api/system/install-and-restart', {
      method: 'POST'
    });
  }
}

const api = new DroplyAPI();
