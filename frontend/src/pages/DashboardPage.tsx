import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ResponsiveContainer,
  AreaChart,
  Area,
  BarChart,
  Bar,
  PieChart,
  Pie,
  Cell,
  XAxis,
  YAxis,
  CartesianGrid,
  Tooltip,
} from 'recharts';
import {
  TrendingUp,
  CheckCircle2,
  AlertTriangle,
  Clock,
  RotateCcw,
  Percent,
  ArrowUpRight,
  Activity,
  Database,
  Server,
  Layers,
} from 'lucide-react';
import { api } from '../lib/api';
import { DashboardDistribution, DashboardSummary, TrendPoint } from '../types';
import { formatCompactCurrency, formatCurrency, formatRelative, cn } from '../lib/format';
import { Badge, Card, PaymentStatusBadge } from '../components/ui';
import { useAuth } from '../context/AuthContext';

const CHART_COLORS = ['#635BFF', '#22D3EE', '#10B981', '#F59E0B', '#F87171', '#94A3B8'];

export function DashboardPage() {
  const { user } = useAuth();
  const [days, setDays] = useState(14);
  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [trends, setTrends] = useState<TrendPoint[]>([]);
  const [dist, setDist] = useState<DashboardDistribution | null>(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    setLoading(true);
    Promise.all([
      api.get<DashboardSummary>(`/dashboard/summary?days=${days}`),
      api.get<TrendPoint[]>(`/dashboard/payment-trends?days=${days}`),
      api.get<DashboardDistribution>('/dashboard/payment-distribution'),
    ])
      .then(([s, t, d]) => {
        setSummary(s.data);
        setTrends(t.data);
        setDist(d.data);
      })
      .finally(() => setLoading(false));
  }, [days]);

  const greeting = () => {
    const h = new Date().getHours();
    if (h < 12) return 'Good morning';
    if (h < 18) return 'Good afternoon';
    return 'Good evening';
  };

  const today = new Intl.DateTimeFormat('en-US', {
    weekday: 'long',
    month: 'long',
    day: 'numeric',
    year: 'numeric',
  }).format(new Date());

  const kpis = [
    {
      label: 'Processed Volume',
      value: summary ? formatCurrency(summary.totalProcessedVolume) : '—',
      icon: TrendingUp,
      accent: 'text-indigo bg-indigo/12 border-indigo/25',
      sub: 'Settled simulation flow',
    },
    {
      label: 'Successful Payments',
      value: summary ? summary.successfulPayments.toLocaleString() : '—',
      icon: CheckCircle2,
      accent: 'text-emerald bg-emerald/12 border-emerald/25',
      sub: 'Captured & settled',
    },
    {
      label: 'Failed Payments',
      value: summary ? summary.failedPayments.toLocaleString() : '—',
      icon: AlertTriangle,
      accent: 'text-danger bg-danger/12 border-danger/25',
      sub: 'Review in Retries',
    },
    {
      label: 'Pending Transactions',
      value: summary ? summary.pendingTransactions.toLocaleString() : '—',
      icon: Clock,
      accent: 'text-amber bg-amber/12 border-amber/25',
      sub: 'Awaiting capture',
    },
    {
      label: 'Total Refunds',
      value: summary ? formatCurrency(summary.totalRefunds) : '—',
      icon: RotateCcw,
      accent: 'text-cyan bg-cyan/12 border-cyan/25',
      sub: 'Full & partial reversals',
    },
    {
      label: 'Success Rate',
      value: summary ? `${summary.successRate.toFixed(1)}%` : '—',
      icon: Percent,
      accent: 'text-emerald bg-emerald/12 border-emerald/25',
      sub: 'Of attempted payments',
    },
  ];

  return (
    <div className="space-y-6">
      {/* Top Greeting Header */}
      <div className="flex flex-col md:flex-row md:items-end justify-between gap-4">
        <div>
          <p className="text-xs font-mono text-text-muted uppercase tracking-wider">{today}</p>
          <h1 className="text-2xl font-semibold tracking-tight text-text-primary mt-1">
            {greeting()}, {user?.fullName?.split(' ')[0] || 'Operator'}
          </h1>
          <p className="text-xs text-text-secondary mt-0.5">
            Real-time snapshot of PayMesh payment orchestration, double-entry ledger balance, and retry health.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <div className="inline-flex rounded-md border border-border bg-surface p-0.5">
            {[7, 14, 30, 90].map((d) => (
              <button
                key={d}
                onClick={() => setDays(d)}
                className={cn(
                  'px-2.5 py-1 text-xs font-medium rounded transition-colors',
                  days === d ? 'bg-indigo text-white' : 'text-text-secondary hover:text-text-primary'
                )}
              >
                {d}D
              </button>
            ))}
          </div>
          <Link
            to="/payments"
            className="inline-flex items-center gap-1.5 h-8 px-3 rounded-md bg-indigo hover:bg-indigo-hover text-white text-xs font-medium transition-colors"
          >
            New Payment <ArrowUpRight className="h-3.5 w-3.5" />
          </Link>
        </div>
      </div>

      {/* KPI Grid */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6 gap-3.5">
        {kpis.map((k) => (
          <Card key={k.label} className="p-4 hover:border-border-strong transition-colors">
            <div className="flex items-center justify-between mb-3">
              <span className="text-[11px] font-medium text-text-secondary">{k.label}</span>
              <div className={cn('h-7 w-7 rounded-md border flex items-center justify-center', k.accent)}>
                <k.icon className="h-3.5 w-3.5" />
              </div>
            </div>
            {loading ? (
              <div className="h-6 w-24 rounded skeleton" />
            ) : (
              <p className="text-lg font-semibold tracking-tight text-text-primary tabular-nums">{k.value}</p>
            )}
            <p className="text-[11px] text-text-muted mt-1">{k.sub}</p>
          </Card>
        ))}
      </div>

      {/* Primary Charts Row */}
      <div className="grid grid-cols-1 xl:grid-cols-12 gap-4">
        <Card className="xl:col-span-8 p-5">
          <div className="flex items-center justify-between mb-4">
            <div>
              <h2 className="text-sm font-semibold text-text-primary">Payment Volume Over Time</h2>
              <p className="text-xs text-text-secondary mt-0.5">Daily settled capture volume (USD) across {days} days</p>
            </div>
            <Badge tone="indigo">Live DB</Badge>
          </div>
          <div className="h-[260px]">
            <ResponsiveContainer width="100%" height="100%">
              <AreaChart data={trends} margin={{ top: 8, right: 8, left: -12, bottom: 0 }}>
                <defs>
                  <linearGradient id="volGrad" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor="#635BFF" stopOpacity={0.35} />
                    <stop offset="95%" stopColor="#635BFF" stopOpacity={0.0} />
                  </linearGradient>
                </defs>
                <CartesianGrid strokeDasharray="3 3" stroke="var(--border-subtle)" vertical={false} />
                <XAxis dataKey="date" tick={{ fontSize: 11, fill: '#94A3B8' }} axisLine={false} tickLine={false} />
                <YAxis
                  tickFormatter={(v) => formatCompactCurrency(v)}
                  tick={{ fontSize: 11, fill: '#94A3B8' }}
                  axisLine={false}
                  tickLine={false}
                />
                <Tooltip
                  contentStyle={{
                    backgroundColor: 'var(--bg-surface)',
                    border: '1px solid var(--border-subtle)',
                    borderRadius: 8,
                    fontSize: 12,
                  }}
                  formatter={(v: number) => [formatCurrency(v), 'Volume']}
                />
                <Area type="monotone" dataKey="volume" stroke="#635BFF" strokeWidth={2} fill="url(#volGrad)" />
              </AreaChart>
            </ResponsiveContainer>
          </div>
        </Card>

        <Card className="xl:col-span-4 p-5">
          <div className="mb-4">
            <h2 className="text-sm font-semibold text-text-primary">Payment Methods</h2>
            <p className="text-xs text-text-secondary mt-0.5">Distribution by rail type</p>
          </div>
          <div className="h-[190px]">
            <ResponsiveContainer width="100%" height="100%">
              <PieChart>
                <Pie
                  data={dist?.byMethod || []}
                  dataKey="count"
                  nameKey="name"
                  innerRadius={52}
                  outerRadius={78}
                  paddingAngle={3}
                  stroke="none"
                >
                  {(dist?.byMethod || []).map((_, idx) => (
                    <Cell key={idx} fill={CHART_COLORS[idx % CHART_COLORS.length]} />
                  ))}
                </Pie>
                <Tooltip
                  contentStyle={{
                    backgroundColor: 'var(--bg-surface)',
                    border: '1px solid var(--border-subtle)',
                    borderRadius: 8,
                    fontSize: 12,
                  }}
                />
              </PieChart>
            </ResponsiveContainer>
          </div>
          <div className="grid grid-cols-2 gap-2 mt-2">
            {(dist?.byMethod || []).map((item, idx) => (
              <div key={item.name} className="flex items-center justify-between text-xs px-2 py-1 rounded bg-elevated/50">
                <div className="flex items-center gap-1.5">
                  <span className="h-2 w-2 rounded-full" style={{ backgroundColor: CHART_COLORS[idx % CHART_COLORS.length] }} />
                  <span className="text-text-secondary">{item.name}</span>
                </div>
                <span className="font-mono font-medium text-text-primary">{item.count}</span>
              </div>
            ))}
          </div>
        </Card>
      </div>

      {/* Secondary Row: Bar chart + System Health */}
      <div className="grid grid-cols-1 xl:grid-cols-12 gap-4">
        <Card className="xl:col-span-7 p-5">
          <div className="mb-4">
            <h2 className="text-sm font-semibold text-text-primary">Successful vs Failed Payments</h2>
            <p className="text-xs text-text-secondary mt-0.5">Daily transaction outcomes</p>
          </div>
          <div className="h-[210px]">
            <ResponsiveContainer width="100%" height="100%">
              <BarChart data={trends} margin={{ top: 4, right: 8, left: -20, bottom: 0 }}>
                <CartesianGrid strokeDasharray="3 3" stroke="var(--border-subtle)" vertical={false} />
                <XAxis dataKey="date" tick={{ fontSize: 11, fill: '#94A3B8' }} axisLine={false} tickLine={false} />
                <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#94A3B8' }} axisLine={false} tickLine={false} />
                <Tooltip
                  contentStyle={{
                    backgroundColor: 'var(--bg-surface)',
                    border: '1px solid var(--border-subtle)',
                    borderRadius: 8,
                    fontSize: 12,
                  }}
                />
                <Bar dataKey="successful" name="Captured" fill="#10B981" radius={[3, 3, 0, 0]} />
                <Bar dataKey="failed" name="Failed" fill="#F87171" radius={[3, 3, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          </div>
        </Card>

        <Card className="xl:col-span-5 p-5 flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between mb-4">
              <div>
                <h2 className="text-sm font-semibold text-text-primary">Engine Health Overview</h2>
                <p className="text-xs text-text-secondary mt-0.5">Distributed components & ledger invariants</p>
              </div>
              <Activity className="h-4 w-4 text-emerald" />
            </div>

            <div className="space-y-2.5">
              {[
                {
                  icon: Layers,
                  label: 'Double-Entry Ledger',
                  value: summary?.ledgerBalanced ? 'Balanced' : 'Attention Required',
                  tone: summary?.ledgerBalanced ? 'success' : 'danger',
                },
                {
                  icon: Database,
                  label: 'Primary Database',
                  value: 'Healthy • UTC',
                  tone: 'success',
                },
                {
                  icon: Server,
                  label: 'Kafka Event Outbox',
                  value: summary?.kafkaEnabled ? 'Connected' : 'Simulation Mode',
                  tone: summary?.kafkaEnabled ? 'success' : 'info',
                },
                {
                  icon: Activity,
                  label: 'Redis Cache / Rate Limit',
                  value: summary?.redisEnabled ? 'Connected' : 'In-Memory Fallback',
                  tone: summary?.redisEnabled ? 'success' : 'info',
                },
              ].map((row) => (
                <div key={row.label} className="flex items-center justify-between rounded-md border border-border bg-elevated/40 px-3 py-2.5">
                  <div className="flex items-center gap-2.5">
                    <row.icon className="h-3.5 w-3.5 text-text-muted" />
                    <span className="text-xs font-medium text-text-primary">{row.label}</span>
                  </div>
                  <Badge tone={row.tone as 'success' | 'danger' | 'info'} dot>
                    {row.value}
                  </Badge>
                </div>
              ))}
            </div>
          </div>

          <div className="mt-4 pt-3 border-t border-border flex items-center justify-between text-xs text-text-secondary">
            <span>Customers: <strong className="text-text-primary font-mono">{summary?.totalCustomers ?? 0}</strong></span>
            <span>Accounts: <strong className="text-text-primary font-mono">{summary?.totalAccounts ?? 0}</strong></span>
            <span>Pending Outbox: <strong className="text-text-primary font-mono">{summary?.pendingOutboxEvents ?? 0}</strong></span>
          </div>
        </Card>
      </div>

      {/* Bottom Tables: Recent Transactions & Latest Refunds */}
      <div className="grid grid-cols-1 xl:grid-cols-12 gap-4">
        <Card className="xl:col-span-8 overflow-hidden">
          <div className="px-5 py-4 border-b border-border flex items-center justify-between">
            <div>
              <h2 className="text-sm font-semibold text-text-primary">Recent Transactions</h2>
              <p className="text-xs text-text-secondary">Latest payment requests across all statuses</p>
            </div>
            <Link to="/payments" className="text-xs text-indigo hover:underline font-medium">
              View all →
            </Link>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-border bg-elevated/40 text-[11px] font-medium uppercase tracking-wider text-text-muted">
                  <th className="px-4 py-2.5">Transaction</th>
                  <th className="px-4 py-2.5">Customer</th>
                  <th className="px-4 py-2.5">Method</th>
                  <th className="px-4 py-2.5 text-right">Amount</th>
                  <th className="px-4 py-2.5">Status</th>
                  <th className="px-4 py-2.5 text-right">Time</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border text-xs">
                {(summary?.recentPayments || []).map((p) => (
                  <tr key={p.id} className="hover:bg-elevated/40 transition-colors">
                    <td className="px-4 py-3 font-mono text-indigo">
                      <Link to={`/payments/${p.id}`} className="hover:underline">
                        {p.transactionId}
                      </Link>
                    </td>
                    <td className="px-4 py-3 font-medium text-text-primary">{p.customerName}</td>
                    <td className="px-4 py-3 text-text-secondary">{p.paymentMethod}</td>
                    <td className="px-4 py-3 text-right font-mono font-medium text-text-primary tabular-nums">
                      {formatCurrency(p.amount, p.currency)}
                    </td>
                    <td className="px-4 py-3">
                      <PaymentStatusBadge status={p.status} />
                    </td>
                    <td className="px-4 py-3 text-right text-text-muted">{formatRelative(p.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>

        <Card className="xl:col-span-4 overflow-hidden">
          <div className="px-5 py-4 border-b border-border flex items-center justify-between">
            <div>
              <h2 className="text-sm font-semibold text-text-primary">Latest Refunds</h2>
              <p className="text-xs text-text-secondary">Recent ledger reversals</p>
            </div>
            <Link to="/refunds" className="text-xs text-indigo hover:underline font-medium">
              View all →
            </Link>
          </div>
          <div className="divide-y divide-border">
            {(summary?.recentRefunds || []).length === 0 ? (
              <p className="p-6 text-xs text-text-muted text-center">No refunds issued yet.</p>
            ) : (
              (summary?.recentRefunds || []).map((r) => (
                <div key={r.id} className="px-5 py-3.5 flex items-center justify-between gap-3 hover:bg-elevated/30 transition-colors">
                  <div className="min-w-0">
                    <p className="text-xs font-medium text-text-primary truncate">{r.customerName}</p>
                    <p className="text-[11px] font-mono text-text-muted truncate">{r.refundRef} • {r.refundType}</p>
                  </div>
                  <div className="text-right shrink-0">
                    <p className="text-xs font-mono font-semibold text-cyan tabular-nums">
                      -{formatCurrency(r.amount, r.currency)}
                    </p>
                    <p className="text-[10px] text-text-muted">{formatRelative(r.createdAt)}</p>
                  </div>
                </div>
              ))
            )}
          </div>
        </Card>
      </div>
    </div>
  );
}
