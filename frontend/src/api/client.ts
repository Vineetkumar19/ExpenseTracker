import axios from 'axios';

// In local dev, '/api' is proxied to localhost:8080 by Vite (see vite.config.ts).
// In production the frontend and backend are on different domains, so the
// full backend URL must be baked in at build time via VITE_API_BASE_URL.
const baseURL = import.meta.env.VITE_API_BASE_URL || '/api';

export const api = axios.create({
  baseURL,
  headers: { 'Content-Type': 'application/json' },
  timeout: 30000,
});

api.interceptors.response.use(
  (res) => res,
  (err) => {
    // Surface the backend's own message when it sent one, otherwise translate
    // the common network failures into something a human can act on.
    const serverMessage = err?.response?.data?.message;
    if (serverMessage) return Promise.reject(new Error(serverMessage));

    if (err?.code === 'ECONNABORTED') {
      return Promise.reject(new Error('The request timed out. Is the backend still running?'));
    }
    if (!err?.response) {
      return Promise.reject(new Error('Cannot reach the backend on port 8080. Is it running?'));
    }
    if (err.response.status === 404) {
      return Promise.reject(new Error('Not found.'));
    }
    return Promise.reject(new Error(err.message || 'Something went wrong.'));
  }
);
