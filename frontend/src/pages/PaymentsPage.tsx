import React, { useCallback, useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  Plus,
  Search,
  Download,
  RefreshCw,
  ArrowLeftRight,
  ChevronLeft,
  ChevronRight,
  Copy,
  Play,
} from 'lucide-react';
import { api, getApiErrorMessage } from '../lib/api';
import { Account, Customer, PageResponse, Payment, PaymentMethod, PaymentStatus, SimulationOutcome } from '../types';
import { exportToCsv, formatCurrency, formatDateTime, generateIdempotencyKey } from '../lib/format';
import { Badge, Button, Card, EmptyState, Input, Modal, PageHeader, PaymentStatusBadge, Select, SkeletonRow } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';

export function PaymentsPage() {
  const { hasRole } = useAuth();
  const { toast } = useToast();
  const [searchParams] = useSearchParams();
  const [data, setData] = useState<PageResponse<Payment> | null>(null);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState(searchParams.get('search') || '');
  const [statusFilter, setStatusFilter] = useState('');
  const [methodFilter, setMethodFilter] = useState('');
  const [page, setPage] = useState(0);

  // Create modal
  const [showCreate, setShowCreate] = useState(false);
  const [customers, setCustomers] = useState<Customer[]>([]);
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [submitting, setSubmitting] = useState(false);
  const [form, setForm] = useState({
    customerId: '',
    sourceAccountId: '',
    amount: '1250.00',
    currency: 'USD',
    paymentMethod: 'CARD' as PaymentMethod,
    description: '',
    idempotencyKey: generateIdempotencyKey('pm_pay'),
    simulationOutcome: 'SUCCESS' as SimulationOutcome,
    processImmediately: true,
  });

  const canWrite = hasRole('ADMIN', 'DEVELOPER', 'FINANCE');

  const fetchPayments = useCallback(() => {
    setLoading(true);
    const params = new URLSearchParams();
    params.set('page', String(page));
    params.set('size', '15');
    if (search.trim()) params.set('search', search.trim());
    if (statusFilter) params.set('status', statusFilter);
    if (methodFilter) params.set('method', methodFilter);

    api
      .get<PageResponse<Payment>>(`/payments?${params.toString()}`)
      .then((res) => setData(res.data))
      .catch((err) => toast('error', 'Failed to load payments', getApiErrorMessage(err)))
      .finally(() => setLoading(false));
  }, [page, search, statusFilter, methodFilter, toast]);

  useEffect(() => {
    fetchPayments();
  }, [fetchPayments]);

  const openCreateModal = async () => {
    setForm((prev) => ({ ...prev, idempotencyKey: generateIdempotencyKey('pm_pay') }));
    setShowCreate(true);
    try {
      const [cRes, aRes] = await Promise.all([
        api.get<PageResponse<Customer>>('/customers?size=100'),
        api.get<PageResponse<Account>>('/accounts?size=100'),
      ]);
      setCustomers(cRes.data.content);
      setAccounts(aRes.data.content.filter((a) => !a.systemAccount));
      if (cRes.data.content.length > 0 && !form.customerId) {
        const firstCus = cRes.data.content[0].id;
        const firstAcc = aRes.data.content.find((a) => a.customerId === firstCus);
        setForm((prev) => ({ ...prev, customerId: firstCus, sourceAccountId: firstAcc?.id || '' }));
      }
    } catch {
      toast('error', 'Could not load customers or accounts');
    }
  };

  const handleCustomerChange = (customerId: string) => {
    const match = accounts.find((a) => a.customerId === customerId);
    setForm((prev) => ({ ...prev, customerId, sourceAccountId: match?.id || '' }));
  };

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      const res = await api.post<Payment>('/payments', {
        customerId: form.customerId,
        sourceAccountId: form.sourceAccountId || undefined,
        amount: Number(form.amount),
        currency: form.currency,
        paymentMethod: form.paymentMethod,
        description: form.description || undefined,
        idempotencyKey: form.idempotencyKey,
        simulationOutcome: form.simulationOutcome,
        processImmediately: form.processImmediately,
      });
      const replayed = res.headers['x-idempotent-replay'] === 'true';
      toast(
        replayed ? 'info' : 'success',
        replayed ? 'Idempotent Replay Returned' : `Payment ${res.data.status}`,
        `${res.data.transactionId} • ${formatCurrency(res.data.amount, res.data.currency)}`
      );
      setShowCreate(false);
      fetchPayments();
    } catch (err) {
      toast('error', 'Payment creation failed', getApiErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleQuickProcess = async (id: string) => {
    try {
      const { data: p } = await api.post<Payment>(`/payments/${id}/process`);
      toast(p.status === 'CAPTURED' ? 'success' : 'error', `Payment ${p.status}`, p.transactionId);
      fetchPayments();
    } catch (err) {
      toast('error', 'Processing failed', getApiErrorMessage(err));
    }
  };

  const handleExport = () => {
    if (!data?.content.length) return;
    exportToCsv(
      'paymesh-payments.csv',
      ['Transaction ID', 'Customer', 'Account', 'Amount', 'Refunded', 'Currency', 'Method', 'Status', 'Idempotency Key', 'Created At'],
      data.content.map((p) => [
        p.transactionId,
        p.customerName,
        p.sourceAccountNumber,
        p.amount,
        p.refundedAmount,
        p.currency,
        p.paymentMethod,
        p.status,
        p.idempotencyKey,
        p.createdAt,
      ])
    );
  };

  const filteredAccounts = accounts.filter((a) => !form.customerId || a.customerId === form.customerId);

  return (
    <div className="space-y-5">
      <PageHeader
        title="Payments"
        subtitle="Create, process, track, and audit simulated payment transactions with strict idempotency."
        actions={
          <>
            <Button variant="secondary" size="sm" onClick={handleExport}>
              <Download className="h-3.5 w-3.5" /> Export CSV
            </Button>
            <Button variant="secondary" size="sm" onClick={fetchPayments}>
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </Button>
            {canWrite && (
              <Button size="sm" onClick={openCreateModal}>
                <Plus className="h-3.5 w-3.5" /> Create Payment
              </Button>
            )}
          </>
        }
      />

      {/* Filter Bar */}
      <Card className="p-3.5 flex flex-col md:flex-row gap-3">
        <div className="relative flex-1">
          <Search className="h-3.5 w-3.5 text-text-muted absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={search}
            onChange={(e) => {
              setPage(0);
              setSearch(e.target.value);
            }}
            placeholder="Search by transaction ID, customer, description, or idempotency key..."
            className="w-full h-9 rounded-md border border-border bg-navy/60 pl-9 pr-3 text-xs text-text-primary placeholder:text-text-muted focus:outline-none focus:border-indigo"
          />
        </div>
        <select
          value={statusFilter}
          onChange={(e) => {
            setPage(0);
            setStatusFilter(e.target.value);
          }}
          className="h-9 rounded-md border border-border bg-navy/60 px-3 text-xs text-text-primary focus:outline-none focus:border-indigo"
        >
          <option value="">All Statuses</option>
          {(['CREATED', 'PROCESSING', 'CAPTURED', 'FAILED', 'CANCELLED', 'PARTIALLY_REFUNDED', 'REFUNDED'] as PaymentStatus[]).map((s) => (
            <option key={s} value={s}>{s}</option>
          ))}
        </select>
        <select
          value={methodFilter}
          onChange={(e) => {
            setPage(0);
            setMethodFilter(e.target.value);
          }}
          className="h-9 rounded-md border border-border bg-navy/60 px-3 text-xs text-text-primary focus:outline-none focus:border-indigo"
        >
          <option value="">All Methods</option>
          {(['CARD', 'ACH', 'WIRE', 'INSTANT_BANK', 'WALLET'] as PaymentMethod[]).map((m) => (
            <option key={m} value={m}>{m}</option>
          ))}
        </select>
      </Card>

      {/* Payments Table */}
      <Card className="overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse">
            <thead>
              <tr className="border-b border-border bg-elevated/40 text-[11px] font-medium uppercase tracking-wider text-text-muted">
                <th className="px-4 py-3">Transaction ID</th>
                <th className="px-4 py-3">Customer</th>
                <th className="px-4 py-3 text-right">Amount</th>
                <th className="px-4 py-3">Method</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Created</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border text-xs">
              {loading ? (
                Array.from({ length: 6 }).map((_, i) => <SkeletonRow key={i} cols={7} />)
              ) : !data?.content.length ? (
                <tr>
                  <td colSpan={7}>
                    <EmptyState
                      icon={ArrowLeftRight}
                      title="No payments found"
                      description="Adjust your search filters or create a new simulated payment request."
                    />
                  </td>
                </tr>
              ) : (
                data.content.map((p) => (
                  <tr key={p.id} className="hover:bg-elevated/40 transition-colors">
                    <td className="px-4 py-3 font-mono">
                      <div className="flex items-center gap-1.5">
                        <Link to={`/payments/${p.id}`} className="text-indigo hover:underline font-medium">
                          {p.transactionId}
                        </Link>
                        <button
                          title="Copy transaction ID"
                          onClick={() => {
                            navigator.clipboard.writeText(p.transactionId);
                            toast('info', 'Copied', p.transactionId);
                          }}
                          className="text-text-muted hover:text-text-primary"
                        >
                          <Copy className="h-3 w-3" />
                        </button>
                      </div>
                    </td>
                    <td className="px-4 py-3">
                      <p className="font-medium text-text-primary">{p.customerName}</p>
                      <p className="text-[11px] font-mono text-text-muted">{p.sourceAccountNumber}</p>
                    </td>
                    <td className="px-4 py-3 text-right font-mono tabular-nums">
                      <p className="font-semibold text-text-primary">{formatCurrency(p.amount, p.currency)}</p>
                      {p.refundedAmount > 0 && (
                        <p className="text-[10px] text-cyan">-{formatCurrency(p.refundedAmount, p.currency)} refunded</p>
                      )}
                    </td>
                    <td className="px-4 py-3">
                      <Badge tone="neutral">{p.paymentMethod}</Badge>
                    </td>
                    <td className="px-4 py-3">
                      <PaymentStatusBadge status={p.status} />
                    </td>
                    <td className="px-4 py-3 text-text-secondary whitespace-nowrap">{formatDateTime(p.createdAt)}</td>
                    <td className="px-4 py-3 text-right">
                      <div className="inline-flex items-center gap-1.5">
                        {canWrite && p.status === 'CREATED' && (
                          <Button variant="secondary" size="sm" onClick={() => handleQuickProcess(p.id)}>
                            <Play className="h-3 w-3" /> Process
                          </Button>
                        )}
                        <Link
                          to={`/payments/${p.id}`}
                          className="inline-flex items-center h-8 px-2.5 rounded-md border border-border hover:bg-elevated text-xs text-text-secondary hover:text-text-primary transition-colors"
                        >
                          Details
                        </Link>
                      </div>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {data && data.totalPages > 1 && (
          <div className="px-4 py-3 border-t border-border flex items-center justify-between text-xs text-text-secondary">
            <span>
              Page <strong className="text-text-primary">{data.page + 1}</strong> of {data.totalPages} ({data.totalElements} records)
            </span>
            <div className="flex items-center gap-1.5">
              <Button variant="secondary" size="sm" disabled={data.first} onClick={() => setPage((p) => Math.max(0, p - 1))}>
                <ChevronLeft className="h-3.5 w-3.5" /> Prev
              </Button>
              <Button variant="secondary" size="sm" disabled={data.last} onClick={() => setPage((p) => p + 1)}>
                Next <ChevronRight className="h-3.5 w-3.5" />
              </Button>
            </div>
          </div>
        )}
      </Card>

      {/* Create Payment Modal */}
      <Modal
        open={showCreate}
        onClose={() => setShowCreate(false)}
        title="Create Simulated Payment"
        description="Requests are protected with SHA-256 idempotency verification."
      >
        <form onSubmit={handleCreate} className="space-y-4">
          <Select
            label="Customer"
            required
            value={form.customerId}
            onChange={(e) => handleCustomerChange(e.target.value)}
          >
            {customers.map((c) => (
              <option key={c.id} value={c.id}>{c.name} ({c.externalRef})</option>
            ))}
          </Select>

          <Select
            label="Source Account"
            required
            value={form.sourceAccountId}
            onChange={(e) => setForm({ ...form, sourceAccountId: e.target.value })}
          >
            {filteredAccounts.map((a) => (
              <option key={a.id} value={a.id}>
                {a.accountNumber} — {formatCurrency(a.balance, a.currency)}
              </option>
            ))}
          </Select>

          <div className="grid grid-cols-2 gap-3">
            <Input
              label="Amount"
              type="number"
              step="0.01"
              min="0.01"
              required
              value={form.amount}
              onChange={(e) => setForm({ ...form, amount: e.target.value })}
              className="font-mono"
            />
            <Select
              label="Currency"
              value={form.currency}
              onChange={(e) => setForm({ ...form, currency: e.target.value })}
            >
              <option value="USD">USD</option>
              <option value="EUR">EUR</option>
              <option value="GBP">GBP</option>
            </Select>
          </div>

          <div className="grid grid-cols-2 gap-3">
            <Select
              label="Payment Method"
              value={form.paymentMethod}
              onChange={(e) => setForm({ ...form, paymentMethod: e.target.value as PaymentMethod })}
            >
              <option value="CARD">Card</option>
              <option value="ACH">ACH</option>
              <option value="WIRE">Wire</option>
              <option value="INSTANT_BANK">Instant Bank</option>
              <option value="WALLET">Wallet</option>
            </Select>
            <Select
              label="Simulated Outcome"
              value={form.simulationOutcome}
              onChange={(e) => setForm({ ...form, simulationOutcome: e.target.value as SimulationOutcome })}
            >
              <option value="SUCCESS">Success (Capture)</option>
              <option value="TEMPORARY_FAILURE">Temporary Failure (Retryable)</option>
              <option value="INSUFFICIENT_FUNDS">Insufficient Funds</option>
              <option value="PERMANENT_FAILURE">Permanent Failure</option>
            </Select>
          </div>

          <Input
            label="Description"
            value={form.description}
            onChange={(e) => setForm({ ...form, description: e.target.value })}
            placeholder="Enterprise subscription invoice #1042"
          />

          <Input
            label="Idempotency Key"
            required
            value={form.idempotencyKey}
            onChange={(e) => setForm({ ...form, idempotencyKey: e.target.value })}
            className="font-mono text-xs"
          />

          <label className="flex items-center gap-2 text-xs text-text-secondary cursor-pointer">
            <input
              type="checkbox"
              checked={form.processImmediately}
              onChange={(e) => setForm({ ...form, processImmediately: e.target.checked })}
              className="rounded border-border accent-indigo"
            />
            Process immediately after creation
          </label>

          <div className="flex justify-end gap-2 pt-2 border-t border-border">
            <Button type="button" variant="secondary" onClick={() => setShowCreate(false)}>
              Cancel
            </Button>
            <Button type="submit" loading={submitting}>
              Create Payment
            </Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
