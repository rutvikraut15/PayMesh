import React, { useCallback, useEffect, useState } from 'react';
import { Scale, Play, CheckCircle2, AlertTriangle } from 'lucide-react';
import { api, getApiErrorMessage } from '../lib/api';
import { ReconciliationRun } from '../types';
import { formatDateTime } from '../lib/format';
import { Badge, Button, Card, EmptyState, PageHeader, PaymentStatusBadge } from '../components/ui';
import { useAuth } from '../context/AuthContext';
import { useToast } from '../context/ToastContext';

export function ReconciliationPage() {
  const { hasRole } = useAuth();
  const { toast } = useToast();
  const [runs, setRuns] = useState<ReconciliationRun[]>([]);
  const [loading, setLoading] = useState(true);
  const [running, setRunning] = useState(false);

  const canRun = hasRole('ADMIN', 'FINANCE');

  const load = useCallback(() => {
    setLoading(true);
    api
      .get<ReconciliationRun[]>('/reconciliation')
      .then((res) => setRuns(res.data))
      .catch((err) => toast('error', 'Failed to load reconciliation history', getApiErrorMessage(err)))
      .finally(() => setLoading(false));
  }, [toast]);

  useEffect(() => {
    load();
  }, [load]);

  const handleRun = async () => {
    setRunning(true);
    try {
      const { data } = await api.post<ReconciliationRun>('/reconciliation/run');
      toast(
        data.discrepancyCount === 0 ? 'success' : 'error',
        `Reconciliation ${data.runRef}`,
        `${data.matchedCount}/${data.totalReviewed} matched • ${data.discrepancyCount} discrepancies`
      );
      load();
    } catch (err) {
      toast('error', 'Reconciliation failed', getApiErrorMessage(err));
    } finally {
      setRunning(false);
    }
  };

  const latest = runs[0];

  return (
    <div className="space-y-5">
      <PageHeader
        title="Reconciliation"
        subtitle="Verify every payment and refund against immutable double-entry ledger postings to detect missing entries or mismatches."
        actions={
          canRun && (
            <Button size="sm" loading={running} onClick={handleRun}>
              <Play className="h-3.5 w-3.5" /> Run Reconciliation
            </Button>
          )
        }
      />

      {latest && (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3.5">
          <Card className="p-4">
            <p className="text-[11px] uppercase text-text-muted">Transactions Reviewed</p>
            <p className="text-2xl font-semibold font-mono text-text-primary mt-1">{latest.totalReviewed}</p>
          </Card>
          <Card className="p-4">
            <p className="text-[11px] uppercase text-text-muted">Matched</p>
            <p className="text-2xl font-semibold font-mono text-emerald mt-1">{latest.matchedCount}</p>
          </Card>
          <Card className="p-4">
            <p className="text-[11px] uppercase text-text-muted">Discrepancies</p>
            <p className="text-2xl font-semibold font-mono text-danger mt-1">{latest.discrepancyCount}</p>
          </Card>
          <Card className="p-4">
            <p className="text-[11px] uppercase text-text-muted">Ledger Balance Check</p>
            <div className="mt-2 flex items-center gap-2">
              {latest.ledgerBalanced ? (
                <>
                  <CheckCircle2 className="h-5 w-5 text-emerald" />
                  <span className="text-sm font-semibold text-emerald">Balanced</span>
                </>
              ) : (
                <>
                  <AlertTriangle className="h-5 w-5 text-danger" />
                  <span className="text-sm font-semibold text-danger">Mismatch</span>
                </>
              )}
            </div>
          </Card>
        </div>
      )}

      <Card className="overflow-hidden">
        <div className="px-5 py-4 border-b border-border">
          <h2 className="text-sm font-semibold text-text-primary">Reconciliation Run History</h2>
        </div>
        {loading ? (
          <div className="p-8 text-center text-xs text-text-muted">Loading reconciliation runs...</div>
        ) : runs.length === 0 ? (
          <EmptyState icon={Scale} title="No reconciliation runs yet" description="Run your first automated reconciliation audit." />
        ) : (
          <div className="divide-y divide-border">
            {runs.map((r) => (
              <div key={r.id} className="p-5 space-y-3 hover:bg-elevated/30 transition-colors">
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                  <div className="flex items-center gap-3">
                    <span className="font-mono text-sm font-semibold text-indigo">{r.runRef}</span>
                    <PaymentStatusBadge status={r.status} />
                  </div>
                  <div className="text-xs text-text-muted">
                    Triggered by <span className="text-text-secondary font-medium">{r.triggeredBy}</span> • {formatDateTime(r.completedAt)}
                  </div>
                </div>
                <div className="flex items-center gap-4 text-xs text-text-secondary flex-wrap">
                  <span>Reviewed: <strong className="text-text-primary font-mono">{r.totalReviewed}</strong></span>
                  <span>Matched: <strong className="text-emerald font-mono">{r.matchedCount}</strong></span>
                  <span>Unmatched: <strong className="text-amber font-mono">{r.unmatchedCount}</strong></span>
                  <span>Discrepancies: <strong className="text-danger font-mono">{r.discrepancyCount}</strong></span>
                  <Badge tone={r.ledgerBalanced ? 'success' : 'danger'}>
                    {r.ledgerBalanced ? 'Ledger Balanced' : 'Ledger Imbalanced'}
                  </Badge>
                </div>
                {r.items.length > 0 && (
                  <div className="rounded-md border border-danger/25 bg-danger/5 p-3 space-y-1.5 text-xs">
                    {r.items.map((item) => (
                      <div key={item.id} className="flex items-start justify-between gap-3">
                        <span className="font-mono text-danger">{item.transactionRef} ({item.issueType})</span>
                        <span className="text-text-secondary">{item.details}</span>
                      </div>
                    ))}
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </Card>
    </div>
  );
}
