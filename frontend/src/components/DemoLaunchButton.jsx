'use client';

import { useRouter } from 'next/navigation';
import { Eye } from 'lucide-react';
import { startDemo } from '@/lib/auth';

/**
 * Drops the visitor straight into the dashboard in guest/demo mode.
 * No account, no backend — the app serves sample data locally.
 */
export default function DemoLaunchButton({ className = '', children }) {
  const router = useRouter();

  const handleClick = () => {
    startDemo();
    router.push('/dashboard');
  };

  return (
    <button type="button" onClick={handleClick} className={className}>
      <Eye className="w-4 h-4" />
      {children || 'Explore the demo'}
    </button>);

}
