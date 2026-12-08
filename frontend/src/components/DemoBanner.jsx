'use client';

import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { Eye, LogIn, X } from 'lucide-react';
import { exitDemo } from '@/lib/auth';

export default function DemoBanner() {
  const router = useRouter();

  const handleExit = () => {
    exitDemo();
    router.push('/');
  };

  return (
    <div className="mb-6 flex flex-col sm:flex-row sm:items-center gap-3 rounded-xl border border-brand/30 bg-brand/10 px-4 py-3 animate-fade-in-up">
      <div className="flex items-start sm:items-center gap-3 flex-1">
        <Eye className="w-5 h-5 text-brand shrink-0 mt-0.5 sm:mt-0" />
        <p className="text-sm text-white">
          <span className="font-semibold">You&rsquo;re exploring the demo.</span>{' '}
          <span className="text-text-secondary">
            Everything here is sample data stored in your browser &mdash; nothing is saved to an account.
          </span>
        </p>
      </div>

      <div className="flex items-center gap-2 shrink-0">
        <Link
          href="/signup"
          className="inline-flex items-center gap-2 rounded-lg bg-brand px-3 py-2 text-sm font-semibold text-white transition-colors hover:bg-brand-light">
          <LogIn className="w-4 h-4" />
          Create an account
        </Link>
        <button
          onClick={handleExit}
          title="Leave demo mode"
          className="inline-flex items-center gap-1 rounded-lg border border-[#2a2a2a] px-3 py-2 text-sm text-text-secondary transition-colors hover:text-white hover:border-[#3f3f3f]">
          <X className="w-4 h-4" />
          Exit
        </button>
      </div>
    </div>);

}
