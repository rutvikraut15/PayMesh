import React from 'react';
import { Shield, GitBranch, Layers, CheckCircle2 } from 'lucide-react';
import { LogoMark } from '../ui';

export function AuthLayout({ children }: { children: React.ReactNode }) {
  return (
    <div className="min-h-screen grid lg:grid-cols-12 bg-navy text-text-primary">
      {/* Left Brand Showcase */}
      <div className="hidden lg:flex lg:col-span-6 relative flex-col justify-between p-12 border-r border-border overflow-hidden bg-surface">
        <div className="absolute inset-0 auth-grid opacity-70 pointer-events-none" />
        <div className="absolute -top-32 -left-32 w-96 h-96 rounded-full bg-indigo/15 blur-3xl pointer-events-none" />
        <div className="absolute -bottom-32 -right-32 w-96 h-96 rounded-full bg-cyan/10 blur-3xl pointer-events-none" />

        <div className="relative z-10 flex items-center gap-3">
          <LogoMark className="h-9 w-9" />
          <div>
            <p className="text-lg font-semibold tracking-tight text-text-primary">PayMesh</p>
            <p className="text-[11px] font-mono text-text-muted uppercase tracking-widest">
              Distributed Payment Engine
            </p>
          </div>
        </div>

        <div className="relative z-10 max-w-md space-y-6">
          <h2 className="text-3xl font-semibold tracking-tight leading-tight text-text-primary">
            Infrastructure-grade payment orchestration, built for precision.
          </h2>
          <p className="text-sm text-text-secondary leading-relaxed">
            Simulate high-integrity payment lifecycles with idempotency guarantees, balanced double-entry accounting,
            automated reconciliation, and exponential backoff recovery.
          </p>

          <div className="space-y-3 pt-2">
            {[
              { icon: Shield, title: 'Idempotent by Design', desc: 'SHA-256 request hashing prevents duplicate charges and payload conflicts.' },
              { icon: Layers, title: 'Immutable Double-Entry Ledger', desc: 'Every capture and refund posts balanced debit and credit journal entries.' },
              { icon: GitBranch, title: 'Transactional Outbox & Retries', desc: 'Kafka-ready event publishing with durable exponential backoff schedules.' },
            ].map((item) => (
              <div key={item.title} className="flex items-start gap-3 rounded-lg border border-border bg-navy/50 p-3.5">
                <div className="h-8 w-8 rounded-md bg-indigo/12 border border-indigo/25 flex items-center justify-center shrink-0">
                  <item.icon className="h-4 w-4 text-indigo" />
                </div>
                <div>
                  <p className="text-xs font-semibold text-text-primary">{item.title}</p>
                  <p className="text-xs text-text-secondary mt-0.5">{item.desc}</p>
                </div>
              </div>
            ))}
          </div>
        </div>

        <div className="relative z-10 flex items-center gap-2 text-xs text-text-muted font-mono">
          <CheckCircle2 className="h-3.5 w-3.5 text-emerald" />
          SIMULATION ENVIRONMENT • ZERO REAL MONEY PROCESSED
        </div>
      </div>

      {/* Right Auth Form */}
      <div className="lg:col-span-6 flex items-center justify-center p-6 sm:p-10">
        <div className="w-full max-w-[400px]">
          <div className="flex items-center gap-2.5 mb-8 lg:hidden">
            <LogoMark className="h-8 w-8" />
            <span className="text-base font-semibold tracking-tight">PayMesh</span>
          </div>
          {children}
        </div>
      </div>
    </div>
  );
}
