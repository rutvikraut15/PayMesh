import React, { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { RotateCcw, Search, RefreshCw, Plus } from 'lucide-react';
import { api, getApiErrorMessage } from '../lib/api';
import { PageResponse, Payment, Refund } from '../types';
import { formatCurrency, formatDateTime, generateIdempotencyKey } from '../lib/format';
import { Badge, Button, Card, EmptyState, Input, Modal, PageHeader, PaymentStatusBadge, Select, SkeletonRow } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';

export function RefundsPage() {
  const { hasRole } = useAuth();
  const { toast } = useToast();
  const [data, setData] = useState<PageResponse<Refund> | null>(null);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');

  const [showCreate, setShowCreate] = useState(false);
  const [eligiblePayments, setEligiblePayments] = useState<Payment[]>([]);
  const [paymentId, setPaymentId] = useState('');
  const [amount, setAmount] = useState('');
  const [reason, setReason] = useState('');
  const [idemKey, setIdemKey] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const canRefund = hasRole('ADMIN', 'FINANCE');

  const fetchRefunds = useCallback(() => {
    setLoading(true);
    const q = search.trim() ? `&search=${encodeURIComponent(search.trim())}` : '';
    api
      .get<PageResponse<Refund>>(`/refunds?size=50${q}`)
      .then((res) => setData(res.data))
      .catch((err) => toast('error', 'Failed to load refunds', getApiErrorMessage(err)))
      .finally(() => setLoading(false));
  }, [search, toast]);

  useEffect(() => {
    fetchRefunds();
  }, [fetchRefunds]);

  const openModal = async () => {
    setIdemKey(generateIdempotencyKey('pm_ref'));
    setShowCreate(true);
    try {
      const [cap, part] = await Promise.all([
        api.get<PageResponse<Payment>>('/payments?status=CAPTURED&size=50'),
        api.get<PageResponse<Payment>>('/payments?status=PARTIALLY_REFUNDED&size=50'),
      ]);
      const combined = [...cap.data.content, ...part.data.content].filter((p) => p.remainingRefundable > 0);
      setEligiblePayments(combined);
      if (combined.length > 0) {
        setPaymentId(combined[0].id);
        setAmount(String(combined[0].remainingRefundable));
      }
    } catch {
      toast('error', 'Failed to fetch refundable payments');
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await api.post('/refunds', {
        paymentId,
        amount: Number(amount),
        reason,
        idempotencyKey: idemKey,
      });
      toast('success', 'Refund issued successfully');
      setShowCreate(false);
      setReason('');
      fetchRefunds();
    } catch (err) {
      toast('error', 'Refund failed', getApiErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-5">
      <PageHeader
        title="Refunds"
        subtitle="Manage full and partial refunds with over-refund prevention and automatic ledger reversals."
        actions={
          <>
            <Button variant="secondary" size="sm" onClick={fetchRefunds}>
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </Button>
            {canRefund && (
              <Button size="sm" onClick={openModal}>
                <Plus className="h-3.5 w-3.5" /> Issue Refund
              </Button>
            )}
          </>
        }
      />

      <Card className="p-3.5">
        <div className="relative max-w-md">
          <Search className="h-3.5 w-3.5 text-text-muted absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search by refund ref, transaction ID, or customer..."
            className="w-full h-9 rounded-md border border-border bg-navy/60 pl-9 pr-3 text-xs text-text-primary placeholder:text-text-muted focus:outline-none focus:border-indigo"
          />
        </div>
      </Card>

      <Card className="overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse text-xs">
            <thead>
              <tr className="border-b border-border bg-elevated/40 text-[11px] uppercase text-text-muted">
                <th className="px-4 py-3">Refund Ref</th>
                <th className="px-4 py-3">Payment</th>
                <th className="px-4 py-3">Customer</th>
                <th className="px-4 py-3">Type</th>
                <th className="px-4 py-3 text-right">Amount</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Reason</th>
                <th className="px-4 py-3 text-right">Date</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {loading ? (
                Array.from({ length: 5 }).map((_, i) => <SkeletonRow key={i} cols={8} />)
              ) : !data?.content.length ? (
                <tr>
                  <td colSpan={8}>
                    <EmptyState icon={RotateCcw} title="No refunds yet" description="Issued refunds and ledger reversals will appear here." />
                  </td>
                </tr>
              ) : (
                data.content.map((r) => (
                  <tr key={r.id} className="hover:bg-elevated/40">
                    <td className="px-4 py-3 font-mono text-cyan">{r.refundRef}</td>
                    <td className="px-4 py-3 font-mono">
                      <Link to={`/payments/${r.paymentId}`} className="text-indigo hover:underline">
                        {r.transactionId}
                      </Link>
                    </td>
                    <td className="px-4 py-3 font-medium text-text-primary">{r.customerName}</td>
                    <td className="px-4 py-3"><Badge tone={r.refundType === 'FULL' ? 'info' : 'warning'}>{r.refundType}</Badge></td>
                    <td className="px-4 py-3 text-right font-mono font-semibold text-text-primary tabular-nums">
                      -{formatCurrency(r.amount, r.currency)}
                    </td>
                    <td className="px-4 py-3"><PaymentStatusBadge status={r.status} /></td>
                    <td className="px-4 py-3 text-text-secondary max-w-[220px] truncate">{r.reason}</td>
                    <td className="px-4 py-3 text-right text-text-muted whitespace-nowrap">{formatDateTime(r.createdAt)}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </Card>

      <Modal open={showCreate} onClose={() => setShowCreate(false)} title="Issue Refund" description="Select a captured payment to reverse fully or partially.">
        <form onSubmit={handleSubmit} className="space-y-4">
          <Select
            label="Eligible Payment"
            required
            value={paymentId}
            onChange={(e) => {
              setPaymentId(e.target.value);
              const found = eligiblePayments.find((p) => p.id === e.target.value);
              if (found) setAmount(String(found.remainingRefundable));
            }}
          >
            {eligiblePayments.map((p) => (
              <option key={p.id} value={p.id}>
                {p.transactionId} — {p.customerName} (Rem: {formatCurrency(p.remainingRefundable, p.currency)})
              </option>
            ))}
          </Select>
          <Input label="Refund Amount" type="number" step="0.01" min="0.01" required value={amount} onChange={(e) => setAmount(e.target.value)} className="font-mono" />
          <Input label="Reason" required minLength={3} value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Customer requested refund" />
          <Input label="Idempotency Key" required value={idemKey} onChange={(e) => setIdemKey(e.target.value)} className="font-mono text-xs" />
          <div className="flex justify-end gap-2 pt-2 border-t border-border">
            <Button type="button" variant="secondary" onClick={() => setShowCreate(false)}>Cancel</Button>
            <Button type="submit" loading={submitting} disabled={!paymentId}>Confirm Refund</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
