export type Role = 'ADMIN' | 'DEVELOPER' | 'FINANCE' | 'VIEWER';

export type PaymentStatus =
  | 'CREATED'
  | 'PROCESSING'
  | 'AUTHORIZED'
  | 'CAPTURED'
  | 'FAILED'
  | 'CANCELLED'
  | 'REFUND_PENDING'
  | 'PARTIALLY_REFUNDED'
  | 'REFUNDED';

export type PaymentMethod = 'CARD' | 'ACH' | 'WIRE' | 'INSTANT_BANK' | 'WALLET';

export type SimulationOutcome =
  | 'SUCCESS'
  | 'INSUFFICIENT_FUNDS'
  | 'TEMPORARY_FAILURE'
  | 'PERMANENT_FAILURE';

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

export interface UserProfile {
  id: string;
  fullName: string;
  email: string;
  role: Role;
  jobTitle?: string;
  active: boolean;
  lastLoginAt?: string;
  createdAt: string;
}

export interface AuthResponse {
  accessToken: string;
  tokenType: string;
  expiresInMs: number;
  user: UserProfile;
}

export interface Customer {
  id: string;
  externalRef: string;
  name: string;
  email: string;
  company?: string;
  phone?: string;
  country: string;
  status: 'ACTIVE' | 'SUSPENDED' | 'INACTIVE';
  riskTier: string;
  createdAt: string;
  updatedAt: string;
}

export interface Account {
  id: string;
  accountNumber: string;
  accountName: string;
  customerId?: string;
  customerName: string;
  accountType: 'CUSTOMER' | 'MERCHANT_CLEARING' | 'SETTLEMENT_RESERVE' | 'FEE_REVENUE';
  balance: number;
  currency: string;
  status: 'ACTIVE' | 'FROZEN' | 'CLOSED';
  systemAccount: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface Payment {
  id: string;
  transactionId: string;
  idempotencyKey: string;
  customerId: string;
  customerName: string;
  customerEmail: string;
  sourceAccountId: string;
  sourceAccountNumber: string;
  amount: number;
  refundedAmount: number;
  remainingRefundable: number;
  currency: string;
  paymentMethod: PaymentMethod;
  status: PaymentStatus;
  simulationOutcome: SimulationOutcome;
  description?: string;
  failureReason?: string;
  failureCode?: string;
  retryable: boolean;
  retryCount: number;
  maxRetries: number;
  nextRetryAt?: string;
  processedAt?: string;
  createdAt: string;
  updatedAt: string;
}

export interface PaymentAttempt {
  id: string;
  attemptNumber: number;
  outcomeStatus: PaymentStatus;
  processorCode?: string;
  processorMessage?: string;
  durationMs: number;
  retryTriggered: boolean;
  createdAt: string;
}

export interface Refund {
  id: string;
  refundRef: string;
  idempotencyKey: string;
  paymentId: string;
  transactionId: string;
  customerName: string;
  amount: number;
  currency: string;
  refundType: 'FULL' | 'PARTIAL';
  status: 'PENDING' | 'SUCCEEDED' | 'FAILED';
  reason: string;
  processedAt?: string;
  createdAt: string;
}

export interface LedgerEntry {
  id: string;
  entryRef: string;
  transactionRef: string;
  paymentId?: string;
  refundId?: string;
  accountId: string;
  accountNumber: string;
  accountName: string;
  entryType: 'DEBIT' | 'CREDIT';
  category: 'PAYMENT_CAPTURE' | 'REFUND_REVERSAL' | 'FEE' | 'ADJUSTMENT';
  debit: number;
  credit: number;
  amount: number;
  currency: string;
  description: string;
  createdAt: string;
}

export interface LedgerSummary {
  totalDebits: number;
  totalCredits: number;
  netBalance: number;
  balanced: boolean;
  totalEntries: number;
}

export interface ReconciliationItem {
  id: string;
  paymentId?: string;
  transactionRef: string;
  issueType: string;
  expectedAmount?: number;
  actualAmount?: number;
  details: string;
}

export interface ReconciliationRun {
  id: string;
  runRef: string;
  status: 'COMPLETED' | 'COMPLETED_WITH_DISCREPANCIES';
  totalReviewed: number;
  matchedCount: number;
  unmatchedCount: number;
  discrepancyCount: number;
  ledgerBalanced: boolean;
  triggeredBy: string;
  completedAt: string;
  items: ReconciliationItem[];
}

export interface RetryOverview {
  totalFailed: number;
  retryEligible: number;
  permanentlyFailed: number;
  failedPayments: Payment[];
}

export interface AuditLog {
  id: string;
  actor: string;
  actorRole?: string;
  action: string;
  entityType: string;
  entityId?: string;
  description: string;
  severity: string;
  createdAt: string;
}

export interface DashboardSummary {
  totalProcessedVolume: number;
  successfulPayments: number;
  failedPayments: number;
  pendingTransactions: number;
  totalRefunds: number;
  successRate: number;
  totalCustomers: number;
  totalAccounts: number;
  ledgerBalanced: boolean;
  pendingOutboxEvents: number;
  environment: string;
  kafkaEnabled: boolean;
  redisEnabled: boolean;
  recentPayments: Payment[];
  recentRefunds: Refund[];
}

export interface TrendPoint {
  date: string;
  volume: number;
  successful: number;
  failed: number;
  pending: number;
}

export interface DistributionItem {
  name: string;
  count: number;
  volume: number;
}

export interface DashboardDistribution {
  byStatus: DistributionItem[];
  byMethod: DistributionItem[];
}
