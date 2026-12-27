import React, { useCallback, useEffect, useState } from 'react';
import { Users, Plus, Search, RefreshCw } from 'lucide-react';
import { api, getApiErrorMessage } from '../lib/api';
import { Customer, PageResponse } from '../types';
import { formatDate } from '../lib/format';
import { Badge, Button, Card, EmptyState, Input, Modal, PageHeader, PaymentStatusBadge, Select, SkeletonRow } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';

export function CustomersPage() {
  const { hasRole } = useAuth();
  const { toast } = useToast();
  const [data, setData] = useState<PageResponse<Customer> | null>(null);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [showCreate, setShowCreate] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [form, setForm] = useState({ name: '', email: '', company: '', country: 'US', riskTier: 'LOW' });

  const canWrite = hasRole('ADMIN', 'DEVELOPER', 'FINANCE');

  const fetchCustomers = useCallback(() => {
    setLoading(true);
    const q = search.trim() ? `&search=${encodeURIComponent(search.trim())}` : '';
    api
      .get<PageResponse<Customer>>(`/customers?size=50${q}`)
      .then((res) => setData(res.data))
      .catch((err) => toast('error', 'Failed to load customers', getApiErrorMessage(err)))
      .finally(() => setLoading(false));
  }, [search, toast]);

  useEffect(() => {
    fetchCustomers();
  }, [fetchCustomers]);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    setSubmitting(true);
    try {
      await api.post('/customers', form);
      toast('success', 'Customer created', form.name);
      setShowCreate(false);
      setForm({ name: '', email: '', company: '', country: 'US', riskTier: 'LOW' });
      fetchCustomers();
    } catch (err) {
      toast('error', 'Could not create customer', getApiErrorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-5">
      <PageHeader
        title="Customers"
        subtitle="Manage fictional merchant and enterprise customer profiles."
        actions={
          <>
            <Button variant="secondary" size="sm" onClick={fetchCustomers}>
              <RefreshCw className="h-3.5 w-3.5" /> Refresh
            </Button>
            {canWrite && (
              <Button size="sm" onClick={() => setShowCreate(true)}>
                <Plus className="h-3.5 w-3.5" /> Add Customer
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
            placeholder="Search by name, company, email, or external ref..."
            className="w-full h-9 rounded-md border border-border bg-navy/60 pl-9 pr-3 text-xs text-text-primary placeholder:text-text-muted focus:outline-none focus:border-indigo"
          />
        </div>
      </Card>

      <Card className="overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse text-xs">
            <thead>
              <tr className="border-b border-border bg-elevated/40 text-[11px] uppercase text-text-muted">
                <th className="px-4 py-3">Customer</th>
                <th className="px-4 py-3">External Ref</th>
                <th className="px-4 py-3">Company</th>
                <th className="px-4 py-3">Country</th>
                <th className="px-4 py-3">Risk Tier</th>
                <th className="px-4 py-3">Status</th>
                <th className="px-4 py-3 text-right">Created</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {loading ? (
                Array.from({ length: 5 }).map((_, i) => <SkeletonRow key={i} cols={7} />)
              ) : !data?.content.length ? (
                <tr>
                  <td colSpan={7}>
                    <EmptyState icon={Users} title="No customers found" description="Create your first fictional customer to start processing payments." />
                  </td>
                </tr>
              ) : (
                data.content.map((c) => (
                  <tr key={c.id} className="hover:bg-elevated/40">
                    <td className="px-4 py-3">
                      <p className="font-medium text-text-primary">{c.name}</p>
                      <p className="text-[11px] text-text-muted">{c.email}</p>
                    </td>
                    <td className="px-4 py-3 font-mono text-indigo">{c.externalRef}</td>
                    <td className="px-4 py-3 text-text-secondary">{c.company || '—'}</td>
                    <td className="px-4 py-3 font-mono text-text-secondary">{c.country}</td>
                    <td className="px-4 py-3">
                      <Badge tone={c.riskTier === 'LOW' ? 'success' : c.riskTier === 'MEDIUM' ? 'warning' : 'danger'}>
                        {c.riskTier}
                      </Badge>
                    </td>
                    <td className="px-4 py-3"><PaymentStatusBadge status={c.status} /></td>
                    <td className="px-4 py-3 text-right text-text-muted">{formatDate(c.createdAt)}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </Card>

      <Modal open={showCreate} onClose={() => setShowCreate(false)} title="Create Customer" description="Add a fictional customer profile to PayMesh.">
        <form onSubmit={handleCreate} className="space-y-4">
          <Input label="Full / Legal Name" required value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} placeholder="Apex Labs Inc." />
          <Input label="Email" type="email" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} placeholder="billing@apexlabs.example" />
          <Input label="Company" value={form.company} onChange={(e) => setForm({ ...form, company: e.target.value })} placeholder="Apex Labs" />
          <div className="grid grid-cols-2 gap-3">
            <Input label="Country Code" maxLength={2} value={form.country} onChange={(e) => setForm({ ...form, country: e.target.value.toUpperCase() })} />
            <Select label="Risk Tier" value={form.riskTier} onChange={(e) => setForm({ ...form, riskTier: e.target.value })}>
              <option value="LOW">Low</option>
              <option value="MEDIUM">Medium</option>
              <option value="HIGH">High</option>
            </Select>
          </div>
          <div className="flex justify-end gap-2 pt-2 border-t border-border">
            <Button type="button" variant="secondary" onClick={() => setShowCreate(false)}>Cancel</Button>
            <Button type="submit" loading={submitting}>Create Customer</Button>
          </div>
        </form>
      </Modal>
    </div>
  );
}
