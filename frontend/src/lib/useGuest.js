'use client';

import { useSyncExternalStore } from 'react';
import { isGuest } from './auth';

const subscribe = (onChange) => {
  if (typeof window === 'undefined') return () => {};
  window.addEventListener('storage', onChange);
  return () => window.removeEventListener('storage', onChange);
};

/**
 * Whether the visitor is browsing in guest/demo mode.
 * Returns false on the server so the markup matches the first client render.
 */
export default function useIsGuest() {
  return useSyncExternalStore(subscribe, isGuest, () => false);
}
