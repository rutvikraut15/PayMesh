import React, { useCallback, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  Copy,
  Download,
  RefreshCw,
  RotateCcw,
  Play,
  XCircle,
  CheckCircle2,
  AlertTriangle,
  Clock,
} from 'lucide-react';
import { api, getApiErrorMessage } from '../lib/api';
import { LedgerEntry, Payment, PaymentAttempt, Refund } from '../types';
import { formatCurrency, formatDateTime, generateIdempotencyKey } from '../lib/format';
import { Badge, Button, Card, Input, Modal, PaymentStatusBadge } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';

export function PaymentDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { hasRole } = useAuth();
  const { toast } = useToast();
  const [payment, setPayment] = useState<Payment | null>(null);
  const [attempts, setAttempts] = useState<PaymentAttempt[]>([]);
  const [ledger, setLedger] = useState<LedgerEntry[]>([]);
  const [refunds, setRefunds] = useState<Refund[]>([]);
  const [loading, setLoading] = useState(true);
  const [actionLoading, setActionLoading] = useState(false);

  const [showRefund, setShowRefund] = useState(false);
  const [refundAmount, setRefundAmount] = useState('');
  const [refundReason, setRefundReason] = useState('');
  const [refundIdem, setRefundIdem] = useState('');

  const canProcess = hasRole('ADMIN', 'DEVELOPER', 'FINANCE');
  const canRefund = hasRole('ADMIN', 'FINANCE');

  const loadAll = useCallback(() => {
    if (!id) return;
    setLoading(true);
    Promise.all([
      api.get<Payment>(`/payments/${id}`),
      api.get<PaymentAttempt[]>(`/payments/${id}/attempts`),
      api.get<LedgerEntry[]>(`/payments/${id}/ledger`),
      api.get<{ content: Refund[] }>(`/refunds?paymentId=${id}&size=50`),
    ])
      .then(([p, a, l, r]) => {
        setPayment(p.data);
        setAttempts(a.data);
        setLedger(l.data);
        setRefunds(r.data.content);
        setRefundAmount(String(p.data.remainingRefundable));
      })
      .catch((err) => toast('error', 'Could not load payment', getApiErrorMessage(err)))
      .finally(() => setLoading(false));
  }, [id, toast]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const performAction = async (endpoint: string, label: string) => {
    if (!payment) return;
    setActionLoading(true);
    try {
      await api.post(`/payments/${payment.id}/${endpoint}`);
      toast('success', `${label} completed`, payment.transactionId);
      loadAll();
    } catch (err) {
      toast('error', `${label} failed`, getApiErrorMessage(err));
    } finally {
      setActionLoading(false);
    }
  };

  const handleRefundSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!payment) return;
    setActionLoading(true);
    try {
      await api.post('/refunds', {
        paymentId: payment.id,
        amount: Number(refundAmount),
        reason: refundReason,
        idempotencyKey: refundIdem,
      });
      toast('success', 'Refund issued', `${formatCurrency(Number(refundAmount), payment.currency)} reversed`);
      setShowRefund(false);
      setRefundReason('');
      loadAll();
    } catch (err) {
      toast('error', 'Refund failed', getApiErrorMessage(err));
    } finally {
      setActionLoading(false);
    }
  };

  const downloadReceipt = () => {
    if (!payment) return;
    const blob = new Blob([JSON.stringify({ payment, attempts, ledger, refunds }, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${payment.transactionId}-details.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  if (loading || !payment) {
    return (
      <div className="space-y-4">
        <div className="h-8 w-48 rounded skeleton" />
        <div className="h-44 rounded-lg skeleton" />
      </div>
    );
  }

  const eligibleRefund = (payment.status === 'CAPTURED' || payment.status === 'PARTIALLY_REFUNDED') && payment.remainingRefundable > 0;

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div className="space-y-1">
          <Link to="/payments" className="inline-flex items-center gap-1.5 text-xs text-text-secondary hover:text-text-primary">
            <ArrowLeft className="h-3.5 w-3.5" /> Back to Payments
          </Link>
          <div className="flex items-center gap-3 flex-wrap">
            <h1 className="text-xl font-semibold font-mono text-text-primary">{payment.transactionId}</h1>
            <PaymentStatusBadge status={payment.status} />
            <button
              onClick={() => {
                navigator.clipboard.writeText(payment.transactionId);
                toast('info', 'Copied Transaction ID');
              }}
              className="text-text-muted hover:text-text-primary"
            >
              <Copy className="h-4 w-4" />
            </button>
          </div>
          <p className="text-xs text-text-secondary">{payment.description || 'Simulated payment transaction'}</p>
        </div>

        <div className="flex items-center gap-2 flex-wrap">
          <Button variant="secondary" size="sm" onClick={downloadReceipt}>
            <Download className="h-3.5 w-3.5" /> Download JSON
          </Button>
          {canProcess && payment.status === 'CREATED' && (
            <>
              <Button variant="danger" size="sm" loading={actionLoading} onClick={() => performAction('cancel', 'Cancel')}>
                <XCircle className="h-3.5 w-3.5" /> Cancel
              </Button>
              <Button size="sm" loading={actionLoading} onClick={() => performAction('process', 'Process')}>
                <Play className="h-3.5 w-3.5" /> Process Payment
              </Button>
            </>
          )}
          {canProcess && payment.status === 'FAILED' && payment.retryable && payment.retryCount < payment.maxRetries && (
            <Button size="sm" loading={actionLoading} onClick={() => performAction('retry', 'Retry')}>
              <RefreshCw className="h-3.5 w-3.5" /> Retry Payment
            </Button>
          )}
          {canRefund && eligibleRefund && (
            <Button
              size="sm"
              onClick={() => {
                setRefundAmount(String(payment.remainingRefundable));
                setRefundIdem(generateIdempotencyKey('pm_ref'));
                setShowRefund(true);
              }}
            >
              <RotateCcw className="h-3.5 w-3.5" /> Issue Refund
            </Button>
          )}
        </div>
      </div>

      {/* Failure Banner */}
      {payment.status === 'FAILED' && payment.failureReason && (
        <div className="rounded-lg border border-danger/30 bg-danger/10 p-4 flex items-start gap-3">
          <AlertTriangle className="h-4 w-4 text-danger shrink-0 mt-0.5" />
          <div className="text-xs">
            <p className="font-semibold text-danger">Failure: {payment.failureCode}</p>
            <p className="text-text-secondary mt-0.5">{payment.failureReason}</p>
            <p className="text-text-muted mt-1 font-mono">
              Retryable: {payment.retryable ? 'YES' : 'NO'} • Attempts: {payment.retryCount}/{payment.maxRetries}
            </p>
          </div>
        </div>
      )}

      {/* Key Summary Grid */}
      <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-4 gap-4">
        <Card className="p-4">
          <p className="text-[11px] uppercase tracking-wider text-text-muted">Amount</p>
          <p className="text-2xl font-semibold font-mono text-text-primary mt-1 tabular-nums">
            {formatCurrency(payment.amount, payment.currency)}
          </p>
          <p className="text-xs text-text-secondary mt-1">
            Refundable: <span className="font-mono text-cyan">{formatCurrency(payment.remainingRefundable, payment.currency)}</span>
          </p>
        </Card>
        <Card className="p-4">
          <p className="text-[11px] uppercase tracking-wider text-text-muted">Customer</p>
          <Link to={`/customers/${payment.customerId}`} className="text-sm font-semibold text-indigo hover:underline block mt-1">
            {payment.customerName}
          </Link>
          <p className="text-xs text-text-secondary mt-0.5">{payment.customerEmail}</p>
        </Card>
        <Card className="p-4">
          <p className="text-[11px] uppercase tracking-wider text-text-muted">Payment Method & Account</p>
          <p className="text-sm font-semibold text-text-primary mt-1">{payment.paymentMethod}</p>
          <p className="text-xs font-mono text-text-secondary mt-0.5">{payment.sourceAccountNumber}</p>
        </Card>
        <Card className="p-4">
          <p className="text-[11px] uppercase tracking-wider text-text-muted">Idempotency Key</p>
          <p className="text-xs font-mono text-text-primary break-all mt-1">{payment.idempotencyKey}</p>
          <p className="text-[11px] text-text-muted mt-1">{formatDateTime(payment.createdAt)}</p>
        </Card>
      </div>

      {/* Attempts Timeline & Ledger Entries */}
      <div className="grid grid-cols-1 xl:grid-cols-12 gap-4">
        <Card className="xl:col-span-5 p-5">
          <h2 className="text-sm font-semibold text-text-primary mb-4">Processing Attempts</h2>
          {attempts.length === 0 ? (
            <p className="text-xs text-text-muted py-4">No processing attempts recorded yet.</p>
          ) : (
            <div className="space-y-4">
              {attempts.map((a) => (
                <div key={a.id} className="flex items-start gap-3">
                  <div className="mt-0.5">
                    {a.outcomeStatus === 'CAPTURED' ? (
                      <CheckCircle2 className="h-4 w-4 text-emerald" />
                    ) : a.outcomeStatus === 'FAILED' ? (
                      <AlertTriangle className="h-4 w-4 text-danger" />
                    ) : (
                      <Clock className="h-4 w-4 text-amber" />
                    )}
                  </div>
                  <div className="flex-1 min-w-0 text-xs">
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-medium text-text-primary">
                        Attempt #{a.attemptNumber} {a.retryTriggered && <Badge tone="indigo" className="ml-1">Retry</Badge>}
                      </span>
                      <span className="font-mono text-text-muted">{a.durationMs}ms</span>
                    </div>
                    <p className="text-text-secondary mt-0.5">{a.processorMessage}</p>
                    <p className="text-[11px] font-mono text-text-muted mt-1">
                      {a.processorCode} • {formatDateTime(a.createdAt)}
                    </p>
                  </div>
                </div>
              ))}
            </div>
          )}
        </Card>

        <Card className="xl:col-span-7 overflow-hidden">
          <div className="px-5 py-4 border-b border-border flex items-center justify-between">
            <h2 className="text-sm font-semibold text-text-primary">Double-Entry Ledger Postings</h2>
            <Badge tone="success">{ledger.length} entries</Badge>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse text-xs">
              <thead>
                <tr className="border-b border-border bg-elevated/40 text-[11px] uppercase text-text-muted">
                  <th className="px-4 py-2.5">Account</th>
                  <th className="px-4 py-2.5">Category</th>
                  <th className="px-4 py-2.5 text-right">Debit</th>
                  <th className="px-4 py-2.5 text-right">Credit</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {ledger.length === 0 ? (
                  <tr>
                    <td colSpan={4} className="px-4 py-6 text-center text-text-muted">
                      No ledger entries posted (payment not captured).
                    </td>
                  </tr>
                ) : (
                  ledger.map((e) => (
                    <tr key={e.id}>
                      <td className="px-4 py-3">
                        <p className="font-medium text-text-primary">{e.accountName}</p>
                        <p className="font-mono text-[10px] text-text-muted">{e.accountNumber}</p>
                      </td>
                      <td className="px-4 py-3">
                        <Badge tone="neutral">{e.category}</Badge>
                      </td>
                      <td className="px-4 py-3 text-right font-mono text-amber tabular-nums">
                        {e.debit > 0 ? formatCurrency(e.debit, e.currency) : '—'}
                      </td>
                      <td className="px-4 py-3 text-right font-mono text-emerald tabular-nums">
                        {e.credit > 0 ? formatCurrency(e.credit, e.currency) : '—'}
                      </td>
                    </tr>
                  ))
                )}
              </tbody>
            </table>
          </div>
        </Card>
      </div>

      {/* Refund History */}
      {refunds.length > 0 && (
        <Card className="overflow-hidden">
          <div className="px-5 py-4 border-b border-border">
            <h2 className="text-sm font-semibold text-text-primary">Refund History</h2>
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse text-xs">
              <thead>
                <tr className="border-b border-border bg-elevated/40 text-[11px] uppercase text-text-muted">
                  <th className="px-4 py-2.5">Refund Ref</th>
                  <th className="px-4 py-2.5">Type</th>
                  <th className="px-4 py-2.5">Reason</th>
                  <th className="px-4 py-2.5 text-right">Amount</th>
                  <th className="px-4 py-2.5">Date</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-border">
                {refunds.map((r) => (
                  <tr key={r.id}>
                    <td className="px-4 py-3 font-mono text-cyan">{r.refundRef}</td>
                    <td className="px-4 py-3"><Badge tone="info">{r.refundType}</Badge></td>
                    <td className="px-4 py-3 text-text-secondary">{r.reason}</td>
                    <td className="px-4 py-3 text-right font-mono text-text-primary">{formatCurrency(r.amount, r.currency)}</td>
                    <td className="px-4 py-3 text-text-muted">{formatDateTime(r.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}

      {/* Refund Modal */}
      <Modal
        open={showRefund}
        onClose={() => setShowRefund(false)}
        title="Issue Refund"
        description={`Remaining refundable balance: ${formatCurrency(payment.remainingRefundable, payment.currency)}`}
      >
        <form onSubmit={handleRefundSubmit} className="space-y-4">
          <Input
            label="Refund Amount"
            type="number"
            step="0.01"
            min="0.01"
            max={payment.remainingRefundable}
            required
            value={refundAmount}
            onChange={(e) => setRefundAmount(e.target.value)}
            className="font-mono"
          />
          <Input
            label="Reason"
            required
            minLength={3}
            value={refundReason}
            onChange={(e) => setRefundReason(e.target.value)}
            placeholder="Customer requested adjustment"
          />
          <Input
            label="Idempotency Key"
            required
            value={refundIdem}
            onChange={(e) => setRefundIdem(e.target.value)}
            className="font-mono text-xs"
          />
          <div className="flex justify-end gap-2 pt-2 border-t border-border">
            <Button type="button" variant="secondary" onClick={() => setShowRefund(false)}>Cancel</Button>
            <Button type="submit" loading={actionLoading}>Confirm Refund</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
