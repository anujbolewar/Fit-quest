import axios from 'axios';
import { getToken, isGuest, logout } from './auth';
import { resolveDemoRequest } from './demo';

const API_URL = process.env.NEXT_PUBLIC_API_URL || 'http://localhost:5000/api';

export const api = axios.create({
  baseURL: API_URL,
  headers: {
    'Content-Type': 'application/json'
  }
});

/**
 * In guest/demo mode, answer the request locally instead of sending it.
 * Axios lets us swap the adapter per request, so no network call is made
 * and the app works with no backend running.
 */
const demoAdapter = (config) => {
  const url = (config.url || '').replace(config.baseURL || '', '');
  const body =
    typeof config.data === 'string' ? JSON.parse(config.data || '{}') : config.data || {};
  const result = resolveDemoRequest(config.method, url, body);

  if (!result) {
    return Promise.reject(
      Object.assign(new Error('Not available in demo mode'), {
        config,
        response: { status: 501, data: { message: 'Not available in demo mode' }, config }
      })
    );
  }

  return Promise.resolve({
    data: result.data,
    status: result.status,
    statusText: 'OK',
    headers: {},
    config
  });
};

// Add a request interceptor to attach the auth token
api.interceptors.request.use(
  (config) => {
    if (isGuest() && !getToken()) {
      config.adapter = demoAdapter;
      return config;
    }

    const token = getToken();
    if (token && config.headers) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => {
    return Promise.reject(error);
  }
);

// Add a response interceptor to handle 401 Unauthorized errors globally
api.interceptors.response.use(
  (response) => {
    return response;
  },
  (error) => {
    if (error.response?.status === 401 && !isGuest()) {
      // Token expired or invalid, clear local storage and force re-login
      if (typeof window !== 'undefined') {
        logout();
        if (window.location.pathname !== '/login' && window.location.pathname !== '/signup') {
          window.location.href = '/login';
        }
      }
    }
    return Promise.reject(error);
  }
);