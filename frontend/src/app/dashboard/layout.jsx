'use client';

import { useEffect, useState } from 'react';
import { hasAccess, startDemo } from '@/lib/auth';
import useIsGuest from '@/lib/useGuest';
import Sidebar from '@/components/Sidebar';
import DemoBanner from '@/components/DemoBanner';
import { Loader2 } from 'lucide-react';

export default function DashboardLayout({ children }) {
  const [ready, setReady] = useState(false);
  const guest = useIsGuest();

  useEffect(() => {
    // No session? Fall back to the demo instead of bouncing visitors to
    // a login wall — the app stays explorable, and the sidebar keeps a
    // Log in button for anyone who wants a real account.
    if (!hasAccess()) {
      startDemo();
      window.dispatchEvent(new Event('storage'));
    }
    // Gate the children on this: the demo flag has to be set before any
    // child fires its first API call, or that call would hit the backend.
    // eslint-disable-next-line react-hooks/set-state-in-effect
    setReady(true);
  }, []);

  if (!ready) {
    return (
      <div className="min-h-screen bg-[#0a0a0a] flex items-center justify-center">
        <Loader2 className="w-8 h-8 text-brand animate-spin" />
      </div>);

  }

  return (
    <div className="min-h-screen bg-[#0a0a0a]">
      <Sidebar />
      <main className="pl-64 min-h-screen">
        <div className="p-8 max-w-7xl mx-auto">
          {guest && <DemoBanner />}
          {children}
        </div>
      </main>
    </div>);

}
