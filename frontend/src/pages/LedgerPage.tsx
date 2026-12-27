import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { BookOpen, CheckCircle2, AlertTriangle, Download, RefreshCw, Search } from 'lucide-react';
import { api, getApiErrorMessage } from '../lib/api';
import { LedgerEntry, LedgerSummary, PageResponse } from '../types';
import { exportToCsv, formatCurrency, formatDateTime } from '../lib/format';
import { Badge, Button, Card, EmptyState, PageHeader, SkeletonRow } from '../components/ui';
import { useToast } from '../context/ToastContext';

export function LedgerPage() {
  const { toast } = useToast();
  const [summary, setSummary] = useState<LedgerSummary | null>(null);
  const [data, setData] = useState<PageResponse<LedgerEntry> | null>(null);
  const [loading, setLoading] = useState(true);
  const [entryType, setEntryType] = useState('');
  const [search, setSearch] = useState('');

  const load = useCallback(() => {
    setLoading(true);
    const params = new URLSearchParams({ size: '50' });
    if (entryType) params.set('entryType', entryType);
    if (search.trim()) params.set('search', search.trim());
    Promise.all([
      api.get<LedgerSummary>('/ledger/summary'),
      api.get<PageResponse<LedgerEntry>>(`/ledger?${params.toString()}`),
    ])
      .then(([s, l]) => {
        setSummary(s.data);
        setData(l.data);
      })
      .catch((err) => toast('error', 'Failed to load ledger', getApiErrorMessage(err)))
      .finally(() => setLoading(false));
  }, [entryType, search, toast]);

  useEffect(() => {
    load();
  }, [load]);

  const handleExport = () => {
    if (!data?.content.length) return;
    exportToCsv(
      'paymesh-ledger.csv',
      ['Entry Ref', 'Transaction Ref', 'Account', 'Type', 'Category', 'Debit', 'Credit', 'Currency', 'Description', 'Timestamp'],
      data.content.map((e) => [e.entryRef, e.transactionRef, e.accountNumber, e.entryType, e.category, e.debit, e.credit, e.currency, e.description, e.createdAt])
    );
  };

  return (
    <div className="space-y-5">
      <PageHeader
        title="Double-Entry Ledger"
        subtitle="Immutable accounting journal. Every financial movement produces strictly balanced debit and credit entries."
        actions={
          <>
            <Button variant="secondary" size="sm" onClick={handleExport}>
              <Download className="h-3.5 w-3.5" /> Export CSV
            </Button>
            <Button variant="secondary" size="sm" onClick={load}>
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </Button>
          </>
        }
      />

      {/* Ledger Invariant Summary */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
        <Card className="p-4">
          <p className="text-[11px] uppercase tracking-wider text-text-muted">Total Debits</p>
          <p className="text-xl font-semibold font-mono text-amber tabular-nums mt-1">
            {summary ? formatCurrency(summary.totalDebits) : '—'}
          </p>
        </Card>
        <Card className="p-4">
          <p className="text-[11px] uppercase tracking-wider text-text-muted">Total Credits</p>
          <p className="text-xl font-semibold font-mono text-emerald tabular-nums mt-1">
            {summary ? formatCurrency(summary.totalCredits) : '—'}
          </p>
        </Card>
        <Card className="p-4">
          <p className="text-[11px] uppercase tracking-wider text-text-muted">Net Ledger Variance</p>
          <p className="text-xl font-semibold font-mono text-text-primary tabular-nums mt-1">
            {summary ? formatCurrency(summary.netBalance) : '—'}
          </p>
        </Card>
        <Card className="p-4 flex flex-col justify-between">
          <p className="text-[11px] uppercase tracking-wider text-text-muted">Integrity Check</p>
          <div className="mt-1 flex items-center gap-2">
            {summary?.balanced ? (
              <>
                <CheckCircle2 className="h-5 w-5 text-emerald" />
                <span className="text-sm font-semibold text-emerald">Balanced ({summary.totalEntries} entries)</span>
              </>
            ) : (
              <>
                <AlertTriangle className="h-5 w-5 text-danger" />
                <span className="text-sm font-semibold text-danger">Out of Balance</span>
              </>
            )}
          </div>
        </Card>
      </div>

      {/* Filters */}
      <Card className="p-3.5 flex flex-col sm:flex-row gap-3">
        <div className="relative flex-1">
          <Search className="h-3.5 w-3.5 text-text-muted absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search by entry ref, transaction ref, account, or description..."
            className="w-full h-9 rounded-md border border-border bg-navy/60 pl-9 pr-3 text-xs text-text-primary placeholder:text-text-muted focus:outline-none focus:border-indigo"
          />
        </div>
        <select
          value={entryType}
          onChange={(e) => setEntryType(e.target.value)}
          className="h-9 rounded-md border border-border bg-navy/60 px-3 text-xs text-text-primary focus:outline-none focus:border-indigo"
        >
          <option value="">All Entry Types</option>
          <option value="DEBIT">DEBIT</option>
          <option value="CREDIT">CREDIT</option>
        </select>
      </Card>

      {/* Entries Table */}
      <Card className="overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse text-xs">
            <thead>
              <tr className="border-b border-border bg-elevated/40 text-[11px] uppercase text-text-muted">
                <th className="px-4 py-3">Entry Ref</th>
                <th className="px-4 py-3">Transaction</th>
                <th className="px-4 py-3">Account</th>
                <th className="px-4 py-3">Type</th>
                <th className="px-4 py-3">Category</th>
                <th className="px-4 py-3 text-right">Debit</th>
                <th className="px-4 py-3 text-right">Credit</th>
                <th className="px-4 py-3 text-right">Timestamp</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {loading ? (
                Array.from({ length: 6 }).map((_, i) => <SkeletonRow key={i} cols={8} />)
              ) : !data?.content.length ? (
                <tr>
                  <td colSpan={8}>
                    <EmptyState icon={BookOpen} title="No ledger entries" description="Entries appear automatically when payments are captured or refunded." />
                  </td>
                </tr>
              ) : (
                data.content.map((e) => (
                  <tr key={e.id} className="hover:bg-elevated/40">
                    <td className="px-4 py-3 font-mono text-text-secondary">{e.entryRef}</td>
                    <td className="px-4 py-3 font-mono">
                      {e.paymentId ? (
                        <Link to={`/payments/${e.paymentId}`} className="text-indigo hover:underline">{e.transactionRef}</Link>
                      ) : (
                        e.transactionRef
                      )}
                    </td>
                    <td className="px-4 py-3">
                      <p className="font-medium text-text-primary">{e.accountName}</p>
                      <p className="text-[10px] font-mono text-text-muted">{e.accountNumber}</p>
                    </td>
                    <td className="px-4 py-3">
                      <Badge tone={e.entryType === 'DEBIT' ? 'warning' : 'success'}>{e.entryType}</Badge>
                    </td>
                    <td className="px-4 py-3"><Badge tone="neutral">{e.category}</Badge></td>
                    <td className="px-4 py-3 text-right font-mono text-amber tabular-nums">
                      {e.debit > 0 ? formatCurrency(e.debit, e.currency) : '—'}
                    </td>
                    <td className="px-4 py-3 text-right font-mono text-emerald tabular-nums">
                      {e.credit > 0 ? formatCurrency(e.credit, e.currency) : '—'}
                    </td>
                    <td className="px-4 py-3 text-right text-text-muted whitespace-nowrap">{formatDateTime(e.createdAt)}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </Card>
    </div>
  );
}
