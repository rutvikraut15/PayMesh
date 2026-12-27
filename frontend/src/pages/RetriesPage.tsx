import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { RefreshCw, AlertTriangle, CheckCircle2, Clock } from 'lucide-react';
import { api, getApiErrorMessage } from '../lib/api';
import { RetryOverview } from '../types';
import { formatCurrency, formatDateTime } from '../lib/format';
import { Badge, Button, Card, EmptyState, PageHeader, SkeletonRow } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';

export function RetriesPage() {
  const { hasRole } = useAuth();
  const { toast } = useToast();
  const [data, setData] = useState<RetryOverview | null>(null);
  const [loading, setLoading] = useState(true);
  const [retryingId, setRetryingId] = useState<string | null>(null);

  const canRetry = hasRole('ADMIN', 'DEVELOPER', 'FINANCE');

  const load = useCallback(() => {
    setLoading(true);
    api
      .get<RetryOverview>('/retries')
      .then((res) => setData(res.data))
      .catch((err) => toast('error', 'Failed to load retry queue', getApiErrorMessage(err)))
      .finally(() => setLoading(false));
  }, [toast]);

  useEffect(() => {
    load();
  }, [load]);

  const handleRetry = async (id: string, txId: string) => {
    setRetryingId(id);
    try {
      const { data: p } = await api.post(`/payments/${id}/retry`);
      toast(p.status === 'CAPTURED' ? 'success' : 'error', `Retry result: ${p.status}`, txId);
      load();
    } catch (err) {
      toast('error', 'Retry failed', getApiErrorMessage(err));
    } finally {
      setRetryingId(null);
    }
  };

  return (
    <div className="space-y-5">
      <PageHeader
        title="Retries & Failure Management"
        subtitle="Inspect failed payments, distinguish retryable transient errors from permanent declines, and trigger recovery."
        actions={
          <Button variant="secondary" size="sm" onClick={load}>
            <RefreshCw className="h-3.5 w-3.5" /> Refresh
          </Button>
        }
      />

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3.5">
        <Card className="p-4">
          <p className="text-[11px] uppercase text-text-muted">Total Failed</p>
          <p className="text-2xl font-semibold font-mono text-danger mt-1">{data?.totalFailed ?? 0}</p>
        </Card>
        <Card className="p-4">
          <p className="text-[11px] uppercase text-text-muted">Retry Eligible</p>
          <p className="text-2xl font-semibold font-mono text-amber mt-1">{data?.retryEligible ?? 0}</p>
        </Card>
        <Card className="p-4">
          <p className="text-[11px] uppercase text-text-muted">Permanently Failed</p>
          <p className="text-2xl font-semibold font-mono text-text-secondary mt-1">{data?.permanentlyFailed ?? 0}</p>
        </Card>
      </div>

      <Card className="overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse text-xs">
            <thead>
              <tr className="border-b border-border bg-elevated/40 text-[11px] uppercase text-text-muted">
                <th className="px-4 py-3">Transaction</th>
                <th className="px-4 py-3">Customer</th>
                <th className="px-4 py-3 text-right">Amount</th>
                <th className="px-4 py-3">Failure Code</th>
                <th className="px-4 py-3">Attempts</th>
                <th className="px-4 py-3">Classification</th>
                <th className="px-4 py-3">Next Backoff Retry</th>
                <th className="px-4 py-3 text-right">Action</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {loading ? (
                Array.from({ length: 4 }).map((_, i) => <SkeletonRow key={i} cols={8} />)
              ) : !data?.failedPayments.length ? (
                <tr>
                  <td colSpan={8}>
                    <EmptyState icon={CheckCircle2} title="Zero failed payments" description="All payment attempts are healthy with no pending retries." />
                  </td>
                </tr>
              ) : (
                data.failedPayments.map((p) => (
                  <tr key={p.id} className="hover:bg-elevated/40">
                    <td className="px-4 py-3 font-mono">
                      <Link to={`/payments/${p.id}`} className="text-indigo hover:underline">{p.transactionId}</Link>
                    </td>
                    <td className="px-4 py-3 font-medium text-text-primary">{p.customerName}</td>
                    <td className="px-4 py-3 text-right font-mono tabular-nums">{formatCurrency(p.amount, p.currency)}</td>
                    <td className="px-4 py-3">
                      <span className="font-mono text-danger">{p.failureCode || 'FAILED'}</span>
                      <p className="text-[11px] text-text-muted max-w-[220px] truncate">{p.failureReason}</p>
                    </td>
                    <td className="px-4 py-3 font-mono text-text-secondary">{p.retryCount} / {p.maxRetries}</td>
                    <td className="px-4 py-3">
                      {p.retryable ? (
                        <Badge tone="warning" dot>Retryable</Badge>
                      ) : (
                        <Badge tone="danger" dot>Permanent</Badge>
                      )}
                    </td>
                    <td className="px-4 py-3 text-text-secondary whitespace-nowrap">
                      {p.nextRetryAt ? (
                        <span className="inline-flex items-center gap-1"><Clock className="h-3 w-3 text-amber" /> {formatDateTime(p.nextRetryAt)}</span>
                      ) : '—'}
                    </td>
                    <td className="px-4 py-3 text-right">
                      {canRetry && p.retryable && p.retryCount < p.maxRetries ? (
                        <Button size="sm" loading={retryingId === p.id} onClick={() => handleRetry(p.id, p.transactionId)}>
                          <RefreshCw className="h-3 w-3" /> Retry Now
                        </Button>
                      ) : (
                        <span className="inline-flex items-center gap-1 text-[11px] text-text-muted">
                          <AlertTriangle className="h-3 w-3" /> Locked
                        </span>
                      )}
                    </td>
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
