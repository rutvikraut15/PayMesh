import React, { useState } from 'react';
import { Shield, User, Sun, Moon, Server } from 'lucide-react';
import { api, getApiErrorMessage } from '../lib/api';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import { useToast } from '../context/ToastContext';
import { Badge, Button, Card, Input, PageHeader } from '../components/ui';

export function SettingsPage() {
  const { user, refreshUser } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const { toast } = useToast();

  const [fullName, setFullName] = useState(user?.fullName || '');
  const [jobTitle, setJobTitle] = useState(user?.jobTitle || '');
  const [savingProfile, setSavingProfile] = useState(false);

  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [savingPw, setSavingPw] = useState(false);

  const handleProfileSave = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingProfile(true);
    try {
      await api.put('/auth/profile', { fullName, jobTitle });
      await refreshUser();
      toast('success', 'Profile updated');
    } catch (err) {
      toast('error', 'Update failed', getApiErrorMessage(err));
    } finally {
      setSavingProfile(false);
    }
  };

  const handlePasswordChange = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingPw(true);
    try {
      await api.post('/auth/change-password', { currentPassword, newPassword });
      setCurrentPassword('');
      setNewPassword('');
      toast('success', 'Password changed successfully');
    } catch (err) {
      toast('error', 'Password change failed', getApiErrorMessage(err));
    } finally {
      setSavingPw(false);
    }
  };

  return (
    <div className="space-y-6 max-w-4xl">
      <PageHeader title="Settings" subtitle="Manage your PayMesh profile, security credentials, and simulation workspace preferences." />

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-5">
        <Card className="p-5 space-y-4">
          <div className="flex items-center gap-2.5 border-b border-border pb-3">
            <User className="h-4 w-4 text-indigo" />
            <h2 className="text-sm font-semibold text-text-primary">Profile</h2>
          </div>
          <form onSubmit={handleProfileSave} className="space-y-4">
            <Input label="Email (read-only)" value={user?.email || ''} disabled />
            <Input label="Full Name" required value={fullName} onChange={(e) => setFullName(e.target.value)} />
            <Input label="Job Title" value={jobTitle} onChange={(e) => setJobTitle(e.target.value)} />
            <div className="flex items-center justify-between pt-2">
              <Badge tone="indigo">Role: {user?.role}</Badge>
              <Button type="submit" size="sm" loading={savingProfile}>Save Profile</Button>
            </div>
          </form>
        </Card>

        <Card className="p-5 space-y-4">
          <div className="flex items-center gap-2.5 border-b border-border pb-3">
            <Shield className="h-4 w-4 text-indigo" />
            <h2 className="text-sm font-semibold text-text-primary">Security & Password</h2>
          </div>
          <form onSubmit={handlePasswordChange} className="space-y-4">
            <Input
              label="Current Password"
              type="password"
              required
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
            />
            <Input
              label="New Password"
              type="password"
              required
              minLength={8}
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
              placeholder="Min. 8 characters"
            />
            <div className="flex justify-end pt-2">
              <Button type="submit" size="sm" loading={savingPw}>Update Password</Button>
            </div>
          </form>
        </Card>
      </div>

      <Card className="p-5 space-y-4">
        <div className="flex items-center gap-2.5 border-b border-border pb-3">
          <Server className="h-4 w-4 text-indigo" />
          <h2 className="text-sm font-semibold text-text-primary">Appearance & Simulation Environment</h2>
        </div>
        <div className="flex items-center justify-between py-2">
          <div>
            <p className="text-sm font-medium text-text-primary">Theme Preference</p>
            <p className="text-xs text-text-secondary">Switch between Deep Midnight Navy dark mode and clean light mode.</p>
          </div>
          <Button variant="secondary" size="sm" onClick={toggleTheme}>
            {theme === 'dark' ? <><Sun className="h-3.5 w-3.5" /> Light Mode</> : <><Moon className="h-3.5 w-3.5" /> Dark Mode</>}
          </Button>
        </div>
        <div className="flex items-center justify-between py-2 border-t border-border">
          <div>
            <p className="text-sm font-medium text-text-primary">Processing Mode</p>
            <p className="text-xs text-text-secondary">All transactions, ledger entries, and refunds are simulated locally.</p>
          </div>
          <Badge tone="info" dot>SIMULATION</Badge>
        </div>
        <div className="flex items-center justify-between py-2 border-t border-border">
          <div>
            <p className="text-sm font-medium text-text-primary">API Documentation</p>
            <p className="text-xs text-text-secondary">Interactive OpenAPI 3 / Swagger specification served by the backend.</p>
          </div>
          <a
            href="http://localhost:8080/swagger-ui.html"
            target="_blank"
            rel="noreferrer"
            className="text-xs font-medium text-indigo hover:underline"
          >
            Open Swagger UI →
          </a>
        </div>
      </Card>
    </div>
  );
}
