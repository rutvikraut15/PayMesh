import React, { useCallback, useEffect, useState } from 'react';
import { ShieldCheck, Search, RefreshCw } from 'lucide-react';
import { api, getApiErrorMessage } from '../lib/api';
import { AuditLog, PageResponse } from '../types';
import { formatDateTime } from '../lib/format';
import { Badge, Button, Card, EmptyState, PageHeader, SkeletonRow } from '../components/ui';
import { useToast } from '../context/ToastContext';

export function AuditLogsPage() {
  const { toast } = useToast();
  const [data, setData] = useState<PageResponse<AuditLog> | null>(null);
  const [loading, setLoading] = useState(true);
  const [search, setSearch] = useState('');
  const [entityFilter, setEntityFilter] = useState('');

  const load = useCallback(() => {
    setLoading(true);
    const params = new URLSearchParams({ size: '60' });
    if (search.trim()) params.set('search', search.trim());
    if (entityFilter) params.set('entityType', entityFilter);
    api
      .get<PageResponse<AuditLog>>(`/audit-logs?${params.toString()}`)
      .then((res) => setData(res.data))
      .catch((err) => toast('error', 'Failed to load audit logs', getApiErrorMessage(err)))
      .finally(() => setLoading(false));
  }, [search, entityFilter, toast]);

  useEffect(() => {
    load();
  }, [load]);

  const severityTone = (sev: string) => {
    if (sev === 'ERROR') return 'danger';
    if (sev === 'WARN') return 'warning';
    return 'info';
  };

  return (
    <div className="space-y-5">
      <PageHeader
        title="Audit Logs"
        subtitle="Enterprise immutable audit trail capturing user actions, payment mutations, refunds, and reconciliation runs."
        actions={
          <Button variant="secondary" size="sm" onClick={load}>
            <RefreshCw className="h-3.5 w-3.5" /> Refresh
          </Button>
        }
      />

      <Card className="p-3.5 flex flex-col sm:flex-row gap-3">
        <div className="relative flex-1">
          <Search className="h-3.5 w-3.5 text-text-muted absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search actor, entity ID, or event description..."
            className="w-full h-9 rounded-md border border-border bg-navy/60 pl-9 pr-3 text-xs text-text-primary placeholder:text-text-muted focus:outline-none focus:border-indigo"
          />
        </div>
        <select
          value={entityFilter}
          onChange={(e) => setEntityFilter(e.target.value)}
          className="h-9 rounded-md border border-border bg-navy/60 px-3 text-xs text-text-primary focus:outline-none focus:border-indigo"
        >
          <option value="">All Entities</option>
          <option value="PAYMENT">PAYMENT</option>
          <option value="REFUND">REFUND</option>
          <option value="CUSTOMER">CUSTOMER</option>
          <option value="ACCOUNT">ACCOUNT</option>
          <option value="RECONCILIATION">RECONCILIATION</option>
          <option value="USER">USER</option>
        </select>
      </Card>

      <Card className="overflow-hidden">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse text-xs">
            <thead>
              <tr className="border-b border-border bg-elevated/40 text-[11px] uppercase text-text-muted">
                <th className="px-4 py-3">Timestamp</th>
                <th className="px-4 py-3">Actor</th>
                <th className="px-4 py-3">Action</th>
                <th className="px-4 py-3">Entity</th>
                <th className="px-4 py-3">Severity</th>
                <th className="px-4 py-3">Description</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-border">
              {loading ? (
                Array.from({ length: 6 }).map((_, i) => <SkeletonRow key={i} cols={6} />)
              ) : !data?.content.length ? (
                <tr>
                  <td colSpan={6}>
                    <EmptyState icon={ShieldCheck} title="No audit events" description="Actions performed across PayMesh will be recorded here." />
                  </td>
                </tr>
              ) : (
                data.content.map((log) => (
                  <tr key={log.id} className="hover:bg-elevated/40">
                    <td className="px-4 py-3 text-text-muted whitespace-nowrap font-mono text-[11px]">
                      {formatDateTime(log.createdAt)}
                    </td>
                    <td className="px-4 py-3">
                      <p className="font-medium text-text-primary">{log.actor}</p>
                      <p className="text-[10px] text-text-muted">{log.actorRole || 'SYSTEM'}</p>
                    </td>
                    <td className="px-4 py-3 font-mono text-indigo text-[11px]">{log.action}</td>
                    <td className="px-4 py-3"><Badge tone="neutral">{log.entityType}</Badge></td>
                    <td className="px-4 py-3"><Badge tone={severityTone(log.severity)}>{log.severity}</Badge></td>
                    <td className="px-4 py-3 text-text-secondary max-w-md">{log.description}</td>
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
