import React, { useCallback, useEffect, useState } from 'react';
import { Wallet, Plus, RefreshCw, ArrowDownCircle } from 'lucide-react';
import { api, getApiErrorMessage } from '../lib/api';
import { Account, Customer, PageResponse } from '../types';
import { formatCurrency, formatDate } from '../lib/format';
import { Badge, Button, Card, EmptyState, Input, Modal, PageHeader, PaymentStatusBadge, Select, SkeletonRow } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';

export function AccountsPage() {
  const { hasRole } = useAuth();
  const { toast } = useToast();
  const [data, setData] = useState<PageResponse<Account> | null>(null);
  const [customers, setCustomers] = useState<Customer[]>([]);
  const [loading, setLoading] = useState(true);

  const [showCreate, setShowCreate] = useState(false);
  const [fundTarget, setFundTarget] = useState<Account | null>(null);
  const [fundAmount, setFundAmount] = useState('5000.00');
  const [submitting, setSubmitting] = useState(false);
  const [form, setForm] = useState({ customerId: '', accountName: '', initialBalance: '10000.00', currency: 'USD' });

  const canWrite = hasRole('ADMIN', 'DEVELOPER', 'FINANCE');
  const canFund = hasRole('ADMIN', 'FINANCE');

  const fetchAccounts = useCallback(() => {
    setLoading(true);
    api
      .get<PageResponse<Account>>('/accounts?size=100')
      .then((res) => setData(res.data))
      .catch((err) => toast('error', 'Failed to load accounts', getApiErrorMessage(err)))
      .finally(() => setLoading(false));
  }, [toast]);

  useEffect(() => {
    fetchAccounts();
  }, [fetchAccounts]);

  const openCreate = async () => {
    setShowCreate(true);
    const { data: c } = await api.get<PageResponse<Customer>>('/customers?size=100');
    setCustomers(c.content);
    if (c.content.length && !form.customerId) {
      setForm((prev) => ({ ...prev, customerId: c.content[0].id }));
    }
  };

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await api.post('/accounts', {
        customerId: form.customerId,
        accountName: form.accountName,
        initialBalance: Number(form.initialBalance),
        currency: form.currency,
      });
      toast('success', 'Account created');
      setShowCreate(false);
      setForm({ customerId: '', accountName: '', initialBalance: '10000.00', currency: 'USD' });
      fetchAccounts();
    } catch (err) {
      toast('error', 'Could not create account', getApiErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  const handleFund = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!fundTarget) return;
    setSubmitting(true);
    try {
      await api.post(`/accounts/${fundTarget.id}/fund`, { amount: Number(fundAmount) });
      toast('success', 'Account funded', `Added ${formatCurrency(Number(fundAmount), fundTarget.currency)}`);
      setFundTarget(null);
      fetchAccounts();
    } catch (err) {
      toast('error', 'Funding failed', getApiErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-5">
      <PageHeader
        title="Accounts"
        subtitle="Fictional customer funding accounts and PayMesh internal clearing treasury accounts."
        actions={
          <>
            <Button variant="secondary" size="sm" onClick={fetchAccounts}>
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </Button>
            {canWrite && (
              <Button size="sm" onClick={openCreate}>
                <Plus className="h-3.5 w-3.5" /> Create Account
              </Button>
            )}
          </>
        }
      />

      <Card className="overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse text-xs">
            <thead>
              <tr className="border-b border-border bg-elevated/40 text-[11px] uppercase text-text-muted">
                <th className="px-4 py-3">Account Number</th>
                <th className="px-4 py-3">Account Holder</th>
                <th className="px-4 py-3">Type</th>
                <th className="px-4 py-3 text-right">Available Balance</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3">Created</th>
                <th className="px-4 py-3 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {loading ? (
                Array.from({ length: 5 }).map((_, i) => <SkeletonRow key={i} cols={7} />)
              ) : !data?.content.length ? (
                <tr>
                  <td colSpan={7}>
                    <EmptyState icon={Wallet} title="No accounts found" description="Create a customer account to begin simulating payments." />
                  </td>
                </tr>
              ) : (
                data.content.map((a) => (
                  <tr key={a.id} className="hover:bg-elevated/40">
                    <td className="px-4 py-3">
                      <p className="font-mono font-medium text-indigo">{a.accountNumber}</p>
                      <p className="text-[11px] text-text-muted">{a.accountName}</p>
                    </td>
                    <td className="px-4 py-3 font-medium text-text-primary">{a.customerName}</td>
                    <td className="px-4 py-3">
                      <Badge tone={a.systemAccount ? 'indigo' : 'neutral'}>{a.accountType}</Badge>
                    </td>
                    <td className="px-4 py-3 text-right font-mono font-semibold text-text-primary tabular-nums">
                      {formatCurrency(a.balance, a.currency)}
                    </td>
                    <td className="px-4 py-3"><PaymentStatusBadge status={a.status} /></td>
                    <td className="px-4 py-3 text-text-muted">{formatDate(a.createdAt)}</td>
                    <td className="px-4 py-3 text-right">
                      {canFund && !a.systemAccount && (
                        <Button variant="secondary" size="sm" onClick={() => setFundTarget(a)}>
                          <ArrowDownCircle className="h-3.5 w-3.5" /> Fund
                        </Button>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </Card>

      <Modal open={showCreate} onClose={() => setShowCreate(false)} title="Create Account" description="Provision a fictional funding account.">
        <form onSubmit={handleCreate} className="space-y-4">
          <Select label="Customer" required value={form.customerId} onChange={(e) => setForm({ ...form, customerId: e.target.value })}>
            {customers.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </Select>
          <Input label="Account Name" required value={form.accountName} onChange={(e) => setForm({ ...form, accountName: e.target.value })} placeholder="Operating USD Account" />
          <div className="grid grid-cols-2 gap-3">
            <Input label="Initial Balance" type="number" step="0.01" min="0" required value={form.initialBalance} onChange={(e) => setForm({ ...form, initialBalance: e.target.value })} className="font-mono" />
            <Select label="Currency" value={form.currency} onChange={(e) => setForm({ ...form, currency: e.target.value })}>
              <option value="USD">USD</option>
              <option value="EUR">EUR</option>
              <option value="GBP">GBP</option>
            </Select>
          </div>
          <div className="flex justify-end gap-2 pt-2 border-t border-border">
            <Button type="button" variant="secondary" onClick={() => setShowCreate(false)}>Cancel</Button>
            <Button type="submit" loading={submitting}>Create Account</Button>
          </div>
        </form>
      </Modal>

      <Modal open={!!fundTarget} onClose={() => setFundTarget(null)} title="Simulate Deposit" description={fundTarget ? `Account: ${fundTarget.accountNumber}` : ''}>
        <form onSubmit={handleFund} className="space-y-4">
          <Input label="Deposit Amount" type="number" step="0.01" min="0.01" required value={fundAmount} onChange={(e) => setFundAmount(e.target.value)} className="font-mono" />
          <div className="flex justify-end gap-2 pt-2 border-t border-border">
            <Button type="button" variant="secondary" onClick={() => setFundTarget(null)}>Cancel</Button>
            <Button type="submit" loading={submitting}>Add Funds</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
