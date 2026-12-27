import React from 'react';
import { X, Loader2 } from 'lucide-react';
import { cn } from '../../lib/format';
import { PaymentStatus } from '../../types';

export function Button({
  variant = 'primary',
  size = 'md',
  loading = false,
  className,
  children,
  disabled,
  ...props
}: React.ButtonHTMLAttributes<HTMLButtonElement> & {
  variant?: 'primary' | 'secondary' | 'ghost' | 'danger' | 'outline';
  size?: 'sm' | 'md' | 'lg';
  loading?: boolean;
}) {
  const variants = {
    primary: 'bg-indigo text-white hover:bg-indigo-hover border border-transparent shadow-sm',
    secondary: 'bg-elevated text-text-primary hover:bg-hover border border-border',
    outline: 'bg-transparent text-text-primary hover:bg-elevated border border-border-strong',
    ghost: 'bg-transparent text-text-secondary hover:text-text-primary hover:bg-elevated border border-transparent',
    danger: 'bg-danger/15 text-danger hover:bg-danger/25 border border-danger/30',
  };
  const sizes = {
    sm: 'h-8 px-3 text-xs gap-1.5',
    md: 'h-9 px-3.5 text-sm gap-2',
    lg: 'h-10 px-4.5 text-sm gap-2',
  };
  return (
    <button
      disabled={disabled || loading}
      className={cn(
        'inline-flex items-center justify-center rounded-md font-medium transition-colors duration-150 focus:outline-none focus:ring-2 focus:ring-indigo/40 disabled:opacity-50 disabled:cursor-not-allowed whitespace-nowrap',
        variants[variant],
        sizes[size],
        className
      )}
      {...props}
    >
      {loading && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
      {children}
    </button>
  );
}

export function Card({ className, children }: { className?: string; children: React.ReactNode }) {
  return (
    <div className={cn('rounded-lg border border-border bg-surface shadow-card', className)}>
      {children}
    </div>
  );
}

export function Input({
  label,
  error,
  className,
  ...props
}: React.InputHTMLAttributes<HTMLInputElement> & { label?: string; error?: string }) {
  return (
    <div className="space-y-1.5">
      {label && <label className="block text-xs font-medium text-text-secondary">{label}</label>}
      <input
        className={cn(
          'w-full h-9 rounded-md border bg-navy/60 px-3 text-sm text-text-primary placeholder:text-text-muted transition-colors focus:outline-none focus:border-indigo focus:ring-1 focus:ring-indigo/40',
          error ? 'border-danger/60' : 'border-border',
          className
        )}
        {...props}
      />
      {error && <p className="text-xs text-danger">{error}</p>}
    </div>
  );
}

export function Select({
  label,
  error,
  className,
  children,
  ...props
}: React.SelectHTMLAttributes<HTMLSelectElement> & { label?: string; error?: string }) {
  return (
    <div className="space-y-1.5">
      {label && <label className="block text-xs font-medium text-text-secondary">{label}</label>}
      <select
        className={cn(
          'w-full h-9 rounded-md border bg-navy/60 px-3 text-sm text-text-primary transition-colors focus:outline-none focus:border-indigo focus:ring-1 focus:ring-indigo/40',
          error ? 'border-danger/60' : 'border-border',
          className
        )}
        {...props}
      >
        {children}
      </select>
      {error && <p className="text-xs text-danger">{error}</p>}
    </div>
  );
}

export function Badge({
  tone = 'neutral',
  dot = false,
  className,
  children,
}: {
  tone?: 'success' | 'warning' | 'danger' | 'info' | 'indigo' | 'neutral';
  dot?: boolean;
  className?: string;
  children: React.ReactNode;
}) {
  const tones = {
    success: 'bg-emerald/10 text-emerald border-emerald/25',
    warning: 'bg-amber/10 text-amber border-amber/25',
    danger: 'bg-danger/10 text-danger border-danger/25',
    info: 'bg-cyan/10 text-cyan border-cyan/25',
    indigo: 'bg-indigo/10 text-indigo border-indigo/25',
    neutral: 'bg-elevated text-text-secondary border-border',
  };
  const dotColors = {
    success: 'bg-emerald',
    warning: 'bg-amber',
    danger: 'bg-danger',
    info: 'bg-cyan',
    indigo: 'bg-indigo',
    neutral: 'bg-text-muted',
  };
  return (
    <span
      className={cn(
        'inline-flex items-center gap-1.5 rounded-full border px-2 py-0.5 text-[11px] font-medium tracking-tight whitespace-nowrap',
        tones[tone],
        className
      )}
    >
      {dot && <span className={cn('h-1.5 w-1.5 rounded-full', dotColors[tone])} />}
      {children}
    </span>
  );
}

export function PaymentStatusBadge({ status }: { status: PaymentStatus | string }) {
  const map: Record<string, { tone: 'success' | 'warning' | 'danger' | 'info' | 'indigo' | 'neutral'; label: string }> = {
    CAPTURED: { tone: 'success', label: 'Captured' },
    SUCCEEDED: { tone: 'success', label: 'Succeeded' },
    ACTIVE: { tone: 'success', label: 'Active' },
    COMPLETED: { tone: 'success', label: 'Matched' },
    AUTHORIZED: { tone: 'info', label: 'Authorized' },
    PROCESSING: { tone: 'indigo', label: 'Processing' },
    CREATED: { tone: 'neutral', label: 'Created' },
    PENDING: { tone: 'warning', label: 'Pending' },
    REFUND_PENDING: { tone: 'warning', label: 'Refund Pending' },
    PARTIALLY_REFUNDED: { tone: 'warning', label: 'Partial Refund' },
    COMPLETED_WITH_DISCREPANCIES: { tone: 'warning', label: 'Discrepancies' },
    REFUNDED: { tone: 'info', label: 'Refunded' },
    FAILED: { tone: 'danger', label: 'Failed' },
    CANCELLED: { tone: 'neutral', label: 'Cancelled' },
    SUSPENDED: { tone: 'danger', label: 'Suspended' },
    FROZEN: { tone: 'danger', label: 'Frozen' },
  };
  const cfg = map[status] || { tone: 'neutral' as const, label: status };
  return (
    <Badge tone={cfg.tone} dot>
      {cfg.label}
    </Badge>
  );
}

export function Modal({
  open,
  onClose,
  title,
  description,
  children,
  maxWidth = 'max-w-lg',
}: {
  open: boolean;
  onClose: () => void;
  title: string;
  description?: string;
  children: React.ReactNode;
  maxWidth?: string;
}) {
  if (!open) return null;
  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/65 backdrop-blur-sm">
      <div className={cn('w-full rounded-xl border border-border bg-surface shadow-panel overflow-hidden', maxWidth)}>
        <div className="flex items-start justify-between px-5 py-4 border-b border-border">
          <div>
            <h3 className="text-base font-semibold text-text-primary">{title}</h3>
            {description && <p className="text-xs text-text-secondary mt-0.5">{description}</p>}
          </div>
          <button
            onClick={onClose}
            className="rounded-md p-1 text-text-muted hover:text-text-primary hover:bg-elevated transition-colors"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
        <div className="p-5 max-h-[80vh] overflow-y-auto">{children}</div>
      </div>
    </div>
  );
}

export function EmptyState({
  icon: Icon,
  title,
  description,
  action,
}: {
  icon: React.ComponentType<{ className?: string }>;
  title: string;
  description: string;
  action?: React.ReactNode;
}) {
  return (
    <div className="flex flex-col items-center justify-center py-14 px-4 text-center">
      <div className="h-11 w-11 rounded-full bg-elevated border border-border flex items-center justify-center mb-3.5">
        <Icon className="h-5 w-5 text-text-muted" />
      </div>
      <h4 className="text-sm font-semibold text-text-primary">{title}</h4>
      <p className="text-xs text-text-secondary mt-1 max-w-sm">{description}</p>
      {action && <div className="mt-4">{action}</div>}
    </div>
  );
}

export function SkeletonRow({ cols = 6 }: { cols?: number }) {
  return (
    <tr className="border-b border-border">
      {Array.from({ length: cols }).map((_, i) => (
        <td key={i} className="px-4 py-3.5">
          <div className="h-3.5 rounded skeleton w-full max-w-[140px]" />
        </td>
      ))}
    </tr>
  );
}

export function PageHeader({
  title,
  subtitle,
  actions,
}: {
  title: string;
  subtitle?: string;
  actions?: React.ReactNode;
}) {
  return (
    <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 mb-6">
      <div>
        <h1 className="text-xl font-semibold tracking-tight text-text-primary">{title}</h1>
        {subtitle && <p className="text-xs text-text-secondary mt-0.5">{subtitle}</p>}
      </div>
      {actions && <div className="flex items-center gap-2 flex-wrap">{actions}</div>}
    </div>
  );
}

export function LogoMark({ className = 'h-7 w-7' }: { className?: string }) {
  return (
    <svg viewBox="0 0 32 32" className={className} fill="none" xmlns="http://www.w3.org/2000/svg">
      <rect width="32" height="32" rx="8" fill="#635BFF" />
      <path d="M8.5 16L14 10.5L19.5 16L14 21.5L8.5 16Z" fill="white" fillOpacity="0.95" />
      <path d="M13 16L18.5 10.5L24 16L18.5 21.5L13 16Z" fill="#22D3EE" fillOpacity="0.85" />
    </svg>
  );
}
