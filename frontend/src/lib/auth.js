import { DEMO_USER, resetDemoState } from './demo';

const TOKEN_KEY = 'fitquest_token';
const USER_KEY = 'fitquest_user';
const DEMO_KEY = 'fitquest_demo';









export const saveToken = (token) => {
  if (typeof window !== 'undefined') {
    localStorage.setItem(TOKEN_KEY, token);
  }
};

export const getToken = () => {
  if (typeof window !== 'undefined') {
    return localStorage.getItem(TOKEN_KEY);
  }
  return null;
};

export const removeToken = () => {
  if (typeof window !== 'undefined') {
    localStorage.removeItem(TOKEN_KEY);
  }
};

export const saveUser = (user) => {
  if (typeof window !== 'undefined') {
    localStorage.setItem(USER_KEY, JSON.stringify(user));
  }
};

export const getUser = () => {
  if (typeof window !== 'undefined') {
    const userStr = localStorage.getItem(USER_KEY);
    if (userStr) {
      try {
        return JSON.parse(userStr);
      } catch (e) {
        return null;
      }
    }
  }
  return null;
};

export const removeUser = () => {
  if (typeof window !== 'undefined') {
    localStorage.removeItem(USER_KEY);
  }
};

export const logout = () => {
  removeToken();
  removeUser();
  exitDemo();
};

export const isAuthenticated = () => {
  return !!getToken();
};

/* ------------------------------------------------------------------ *
 * Guest / demo mode
 *
 * A visitor can explore the whole app without an account: every API
 * call is answered from local sample data (see lib/demo.js) and nothing
 * is sent to the backend.
 * ------------------------------------------------------------------ */

export const isGuest = () => {
  if (typeof window === 'undefined') return false;
  return window.localStorage.getItem(DEMO_KEY) === 'true';
};

export const startDemo = () => {
  if (typeof window === 'undefined') return;
  window.localStorage.setItem(DEMO_KEY, 'true');
};

export const exitDemo = () => {
  if (typeof window === 'undefined') return;
  window.localStorage.removeItem(DEMO_KEY);
  resetDemoState();
};

/** True when the app has something to show: a real session or the demo. */
export const hasAccess = () => isAuthenticated() || isGuest();

/** The signed-in user, or the stand-in guest profile in demo mode. */
export const getCurrentUser = () => (isAuthenticated() ? getUser() : isGuest() ? DEMO_USER : null);