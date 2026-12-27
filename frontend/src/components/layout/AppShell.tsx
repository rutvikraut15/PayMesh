import React, { useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import {
  LayoutDashboard,
  ArrowLeftRight,
  RotateCcw,
  Users,
  Wallet,
  BookOpen,
  Scale,
  RefreshCw,
  ShieldCheck,
  Settings,
  Search,
  Bell,
  Sun,
  Moon,
  LogOut,
  Menu,
  X,
  ChevronRight,
  Activity,
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { useTheme } from '../../context/ThemeContext';
import { Badge, LogoMark } from '../ui';
import { cn } from '../../lib/format';

const NAV_GROUPS = [
  {
    label: 'Overview',
    items: [
      { to: '/', label: 'Dashboard', icon: LayoutDashboard, end: true },
      { to: '/payments', label: 'Payments', icon: ArrowLeftRight },
      { to: '/refunds', label: 'Refunds', icon: RotateCcw },
    ],
  },
  {
    label: 'Directory',
    items: [
      { to: '/customers', label: 'Customers', icon: Users },
      { to: '/accounts', label: 'Accounts', icon: Wallet },
    ],
  },
  {
    label: 'Financial Core',
    items: [
      { to: '/ledger', label: 'Ledger', icon: BookOpen },
      { to: '/reconciliation', label: 'Reconciliation', icon: Scale },
      { to: '/retries', label: 'Retries & Failures', icon: RefreshCw },
    ],
  },
  {
    label: 'Governance',
    items: [
      { to: '/audit-logs', label: 'Audit Logs', icon: ShieldCheck },
      { to: '/settings', label: 'Settings', icon: Settings },
    ],
  },
];

export function AppShell() {
  const { user, logout } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const navigate = useNavigate();
  const [mobileOpen, setMobileOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [showNotifs, setShowNotifs] = useState(false);
  const [showUserMenu, setShowUserMenu] = useState(false);

  const handleGlobalSearch = (e: React.FormEvent) => {
    e.preventDefault();
    if (!searchQuery.trim()) return;
    navigate(`/payments?search=${encodeURIComponent(searchQuery.trim())}`);
    setSearchQuery('');
  };

  const SidebarContent = (
    <div className="flex flex-col h-full bg-surface border-r border-border">
      {/* Brand */}
      <div className="h-14 px-4 flex items-center justify-between border-b border-border shrink-0">
        <NavLink to="/" className="flex items-center gap-2.5">
          <LogoMark className="h-7 w-7" />
          <div className="leading-tight">
            <span className="text-sm font-semibold tracking-tight text-text-primary">PayMesh</span>
            <span className="block text-[10px] font-mono text-text-muted tracking-wider uppercase">Engine v1.0</span>
          </div>
        </NavLink>
        <button onClick={() => setMobileOpen(false)} className="lg:hidden text-text-muted hover:text-text-primary">
          <X className="h-4 w-4" />
        </button>
      </div>

      {/* Navigation */}
      <nav className="flex-1 overflow-y-auto px-3 py-4 space-y-5">
        {NAV_GROUPS.map((group) => (
          <div key={group.label}>
            <p className="px-2.5 mb-1.5 text-[10px] font-semibold uppercase tracking-wider text-text-muted">
              {group.label}
            </p>
            <div className="space-y-0.5">
              {group.items.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.end}
                  onClick={() => setMobileOpen(false)}
                  className={({ isActive }) =>
                    cn(
                      'group flex items-center gap-2.5 rounded-md px-2.5 py-2 text-[13px] font-medium transition-colors duration-150',
                      isActive
                        ? 'bg-indigo/12 text-text-primary border border-indigo/25'
                        : 'text-text-secondary hover:text-text-primary hover:bg-elevated border border-transparent'
                    )
                  }
                >
                  {({ isActive }) => (
                    <>
                      <item.icon
                        className={cn(
                          'h-4 w-4 shrink-0 transition-colors',
                          isActive ? 'text-indigo' : 'text-text-muted group-hover:text-text-secondary'
                        )}
                      />
                      <span className="flex-1">{item.label}</span>
                      {isActive && <ChevronRight className="h-3.5 w-3.5 text-indigo/70" />}
                    </>
                  )}
                </NavLink>
              ))}
            </div>
          </div>
        ))}
      </nav>

      {/* Engine Status Footer */}
      <div className="p-3 border-t border-border shrink-0">
        <div className="rounded-md bg-elevated/70 border border-border px-3 py-2.5">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <span className="relative flex h-2 w-2">
                <span className="animate-ping absolute inline-flex h-full w-full rounded-full bg-emerald opacity-60" />
                <span className="relative inline-flex rounded-full h-2 w-2 bg-emerald" />
              </span>
              <span className="text-[11px] font-medium text-text-primary">Ledger Operational</span>
            </div>
            <Activity className="h-3.5 w-3.5 text-text-muted" />
          </div>
          <p className="text-[10px] text-text-muted mt-1 font-mono">MODE: SIMULATION • DOUBLE-ENTRY</p>
        </div>
      </div>
    </div>
  );

  return (
    <div className="min-h-screen flex bg-navy text-text-primary">
      {/* Desktop Sidebar */}
      <aside className="hidden lg:block w-60 shrink-0 sticky top-0 h-screen">{SidebarContent}</aside>

      {/* Mobile Drawer */}
      {mobileOpen && (
        <div className="fixed inset-0 z-50 lg:hidden flex">
          <div className="w-64 h-full">{SidebarContent}</div>
          <div className="flex-1 bg-black/60 backdrop-blur-sm" onClick={() => setMobileOpen(false)} />
        </div>
      )}

      {/* Main Area */}
      <div className="flex-1 flex flex-col min-w-0">
        {/* Top Utility Bar */}
        <header className="sticky top-0 z-30 h-14 bg-navy/85 backdrop-blur-md border-b border-border px-4 lg:px-6 flex items-center justify-between gap-4">
          <div className="flex items-center gap-3 flex-1 min-w-0">
            <button
              onClick={() => setMobileOpen(true)}
              className="lg:hidden rounded-md p-1.5 text-text-secondary hover:text-text-primary hover:bg-elevated"
            >
              <Menu className="h-5 w-5" />
            </button>

            <form onSubmit={handleGlobalSearch} className="relative max-w-md w-full hidden sm:block">
              <Search className="h-3.5 w-3.5 text-text-muted absolute left-3 top-1/2 -translate-y-1/2" />
              <input
                type="text"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Search transactions, customers, idempotency keys..."
                className="w-full h-8 rounded-md border border-border bg-surface/80 pl-9 pr-3 text-xs text-text-primary placeholder:text-text-muted focus:outline-none focus:border-indigo focus:ring-1 focus:ring-indigo/30 transition-colors"
              />
            </form>
          </div>

          <div className="flex items-center gap-2">
            <Badge tone="info" dot className="hidden md:inline-flex font-mono uppercase tracking-wide text-[10px]">
              Simulation
            </Badge>

            <button
              onClick={toggleTheme}
              title="Toggle light/dark theme"
              className="h-8 w-8 rounded-md border border-border bg-surface hover:bg-elevated flex items-center justify-center text-text-secondary hover:text-text-primary transition-colors"
            >
              {theme === 'dark' ? <Sun className="h-3.5 w-3.5" /> : <Moon className="h-3.5 w-3.5" />}
            </button>

            {/* Notifications */}
            <div className="relative">
              <button
                onClick={() => {
                  setShowNotifs(!showNotifs);
                  setShowUserMenu(false);
                }}
                className="relative h-8 w-8 rounded-md border border-border bg-surface hover:bg-elevated flex items-center justify-center text-text-secondary hover:text-text-primary transition-colors"
              >
                <Bell className="h-3.5 w-3.5" />
                <span className="h-1.5 w-1.5 rounded-full bg-indigo absolute top-1.5 right-1.5" />
              </button>
              {showNotifs && (
                <div className="absolute right-0 mt-2 w-80 rounded-lg border border-border bg-surface shadow-panel p-3 z-40">
                  <div className="flex items-center justify-between mb-2">
                    <span className="text-xs font-semibold text-text-primary">System Notifications</span>
                    <Badge tone="indigo">Live</Badge>
                  </div>
                  <div className="space-y-2 text-xs">
                    <div className="rounded-md bg-elevated/60 p-2.5 border border-border">
                      <p className="font-medium text-text-primary">Double-Entry Ledger Verified</p>
                      <p className="text-text-secondary mt-0.5">All captured transactions and reversals balance strictly.</p>
                    </div>
                    <div className="rounded-md bg-elevated/60 p-2.5 border border-border">
                      <p className="font-medium text-text-primary">Simulation Mode Active</p>
                      <p className="text-text-secondary mt-0.5">No real banks or payment gateways are connected.</p>
                    </div>
                  </div>
                </div>
              )}
            </div>

            {/* User Menu */}
            <div className="relative">
              <button
                onClick={() => {
                  setShowUserMenu(!showUserMenu);
                  setShowNotifs(false);
                }}
                className="flex items-center gap-2 rounded-md border border-border bg-surface hover:bg-elevated px-2.5 h-8 transition-colors"
              >
                <div className="h-5 w-5 rounded-full bg-indigo/20 border border-indigo/40 text-indigo text-[10px] font-semibold flex items-center justify-center">
                  {user?.fullName?.slice(0, 1).toUpperCase() || 'U'}
                </div>
                <span className="text-xs font-medium text-text-primary hidden sm:inline max-w-[120px] truncate">
                  {user?.fullName}
                </span>
              </button>
              {showUserMenu && (
                <div className="absolute right-0 mt-2 w-56 rounded-lg border border-border bg-surface shadow-panel py-1.5 z-40">
                  <div className="px-3 py-2 border-b border-border">
                    <p className="text-xs font-semibold text-text-primary truncate">{user?.fullName}</p>
                    <p className="text-[11px] text-text-muted truncate">{user?.email}</p>
                    <div className="mt-1.5">
                      <Badge tone="indigo">{user?.role}</Badge>
                    </div>
                  </div>
                  <button
                    onClick={() => {
                      setShowUserMenu(false);
                      navigate('/settings');
                    }}
                    className="w-full px-3 py-2 text-left text-xs text-text-secondary hover:text-text-primary hover:bg-elevated flex items-center gap-2"
                  >
                    <Settings className="h-3.5 w-3.5" /> Settings & Security
                  </button>
                  <button
                    onClick={() => {
                      logout();
                      navigate('/login');
                    }}
                    className="w-full px-3 py-2 text-left text-xs text-danger hover:bg-danger/10 flex items-center gap-2"
                  >
                    <LogOut className="h-3.5 w-3.5" /> Sign Out
                  </button>
                </div>
              )}
            </div>
          </div>
        </header>

        {/* Page Content */}
        <main className="flex-1 p-4 lg:p-6 max-w-[1520px] w-full mx-auto">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
