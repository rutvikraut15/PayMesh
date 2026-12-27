import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { Eye, EyeOff, ArrowRight, ShieldAlert } from 'lucide-react';
import { AuthLayout } from '../../components/layout/AuthLayout';
import { Button, Input } from '../../components/ui';
import { useAuth } from '../../context/AuthContext';
import { getApiErrorMessage } from '../../lib/api';

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [email, setEmail] = useState('admin@paymesh.dev');
  const [password, setPassword] = useState('Admin@PayMesh2026!');
  const [showPw, setShowPw] = useState(false);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      await login(email, password);
      navigate('/');
    } catch (err) {
      setError(getApiErrorMessage(err, 'Invalid email or password.'));
    } finally {
      setLoading(false);
    }
  };

  return (
    <AuthLayout>
      <div className="space-y-6">
        <div>
          <h1 className="text-2xl font-semibold tracking-tight text-text-primary">Sign in to PayMesh</h1>
          <p className="text-xs text-text-secondary mt-1">
            Access the payment orchestration and double-entry ledger console.
          </p>
        </div>

        {error && (
          <div className="flex items-start gap-2.5 rounded-md border border-danger/30 bg-danger/10 px-3.5 py-2.5 text-xs text-danger">
            <ShieldAlert className="h-4 w-4 shrink-0 mt-0.5" />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <Input
            label="Work email"
            type="email"
            required
            value={email}
            onChange={(e) => setEmail(e.target.value)}
            placeholder="you@company.dev"
          />

          <div className="space-y-1.5">
            <div className="flex items-center justify-between">
              <label className="text-xs font-medium text-text-secondary">Password</label>
              <Link to="/forgot-password" className="text-xs text-indigo hover:underline">
                Forgot password?
              </Link>
            </div>
            <div className="relative">
              <input
                type={showPw ? 'text' : 'password'}
                required
                value={password}
                onChange={(e) => setPassword(e.target.value)}
                placeholder="••••••••••••"
                className="w-full h-9 rounded-md border border-border bg-navy/60 pl-3 pr-10 text-sm text-text-primary placeholder:text-text-muted focus:outline-none focus:border-indigo focus:ring-1 focus:ring-indigo/40"
              />
              <button
                type="button"
                onClick={() => setShowPw(!showPw)}
                className="absolute right-2.5 top-1/2 -translate-y-1/2 text-text-muted hover:text-text-primary"
              >
                {showPw ? <EyeOff className="h-4 w-4" /> : <Eye className="h-4 w-4" />}
              </button>
            </div>
          </div>

          <Button type="submit" loading={loading} className="w-full h-10">
            Sign in <ArrowRight className="h-4 w-4" />
          </Button>
        </form>

        <div className="rounded-lg border border-border bg-surface/60 p-3.5 text-xs space-y-1.5">
          <p className="font-medium text-text-primary">Demo Simulation Credentials</p>
          <p className="text-text-secondary font-mono text-[11px]">Admin: admin@paymesh.dev / Admin@PayMesh2026!</p>
          <p className="text-text-secondary font-mono text-[11px]">Finance: finance@paymesh.dev / Finance@2026!</p>
          <p className="text-text-secondary font-mono text-[11px]">Developer: dev@paymesh.dev / Developer@2026!</p>
        </div>

        <p className="text-center text-xs text-text-secondary">
          New to PayMesh?{' '}
          <Link to="/register" className="text-indigo font-medium hover:underline">
            Create an account
          </Link>
        </p>
      </div>
    </AuthLayout>
  );
}
