import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, CheckCircle2, ShieldAlert } from 'lucide-react';
import { AuthLayout } from '../../components/layout/AuthLayout';
import { Button, Input } from '../../components/ui';
import { api, getApiErrorMessage } from '../../lib/api';

export function ForgotPasswordPage() {
  const [email, setEmail] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [result, setResult] = useState<{ message: string; simulatedResetToken?: string } | null>(null);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const { data } = await api.post('/auth/forgot-password', { email });
      setResult(data);
    } catch (err) {
      setError(getApiErrorMessage(err));
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthLayout>
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-text-primary">Reset your password</h1>
          <p className="text-xs text-text-secondary mt-1">
            Enter your account email to generate a simulated password reset token.
          </p>
        </div>

        {error && (
          <div className="flex items-start gap-2.5 rounded-md border border-danger/30 bg-danger/10 px-3.5 py-2.5 text-xs text-danger">
            <ShieldAlert className="h-4 w-4 shrink-0 mt-0.5" />
            <span>{error}</span>
          </div>
        )}

        {result ? (
          <div className="rounded-lg border border-emerald/30 bg-emerald/10 p-4 space-y-3 text-xs">
            <div className="flex items-center gap-2 text-emerald font-medium">
              <CheckCircle2 className="h-4 w-4" />
              <span>Reset token generated</span>
            </div>
            <p className="text-text-secondary">{result.message}</p>
            {result.simulatedResetToken && (
              <div className="space-y-2">
                <p className="font-mono text-[11px] bg-navy/70 border border-border rounded p-2 break-all text-text-primary">
                  {result.simulatedResetToken}
                </p>
                <Link
                  to={`/reset-password?token=${encodeURIComponent(result.simulatedResetToken)}`}
                  className="inline-flex text-indigo font-medium hover:underline"
                >
                  Continue to reset password →
                </Link>
              </div>
            )}
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="space-y-4">
            <Input
              label="Account email"
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="admin@paymesh.dev"
            />
            <Button type="submit" loading={loading} className="w-full h-10">
              Generate reset token
            </Button>
          </form>
        )}

        <Link to="/login" className="inline-flex items-center gap-1.5 text-xs text-text-secondary hover:text-text-primary">
          <ArrowLeft className="h-3.5 w-3.5" /> Back to sign in
        </Link>
      </div>
    </AuthLayout>
  );
}
