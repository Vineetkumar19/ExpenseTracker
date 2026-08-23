export type TxnType = 'DEBIT' | 'CREDIT';

export interface Category {
  id: number;
  name: string;
  type: TxnType | 'BOTH';
  icon?: string;
  color?: string;
  active: boolean;
}

export interface PaymentSource {
  id: number;
  name: string;
  active: boolean;
}

export interface Transaction {
  id: number;
  date: string; // ISO date
  amount: number;
  type: TxnType;
  merchant: string;
  categoryId: number | null;
  categoryName?: string;
  paymentSource: string;
  note?: string;
  recurringId?: number | null;
  source?: TransactionSource;
}

export type Frequency = 'MONTHLY' | 'WEEKLY' | 'YEARLY';

export interface RecurringPayment {
  id: number;
  name: string;
  amount: number;
  frequency: Frequency;
  dueDay: number;
  categoryId: number | null;
  categoryName?: string;
  active: boolean;
  startDate?: string;
  endDate?: string | null;
}

export interface Budget {
  id?: number;
  year: number;
  month: number; // 1-12
  totalBudget: number;
  recurringBudget: number;
}

export interface DashboardSummary {
  month: string; // yyyy-MM
  income: number;
  totalExpense: number;
  recurringCommitted: number;
  variableAllowance: number;
  variableSpent: number;
  variableRemaining: number;
  totalBudget: number;
  recentTransactions: Transaction[];
  upcomingRecurring: RecurringPayment[];
}

export interface CategoryTotal {
  categoryId: number;
  categoryName: string;
  total: number;
  percent: number;
}

export interface MonthlyAnalytics {
  month: string;
  totalIncome: number;
  totalExpense: number;
  categoryTotals: CategoryTotal[];
  dailySpending: { date: string; amount: number }[];
  topMerchants: { merchant: string; total: number }[];
}

export interface YearlyRow {
  month: string;
  income: number;
  recurring: number;
  variable: number;
  totalExpense: number;
}

export interface YearlyAnalytics {
  year: number;
  rows: YearlyRow[];
  totalIncome: number;
  totalExpense: number;
  totalRecurring: number;
  totalVariable: number;
  averageMonthlySpend: number;
  highestSpendMonth: string;
  categoryTotals: CategoryTotal[];
}

export interface CompareCategory {
  categoryName: string;
  from: number;
  to: number;
  change: number;
}

export interface CompareResult {
  from: string;
  to: string;
  categories: CompareCategory[];
  totalFrom: number;
  totalTo: number;
  summary: string;
}

// ---- PDF-to-PDF month comparison ----
// The hosted database is reset periodically, so cross-month analysis reads the
// downloaded monthly PDFs instead of stored history.
export type CompareStatus = 'ONLY_A' | 'ONLY_B' | 'BOTH';

export interface CompareLine {
  name: string;
  a: number;
  b: number;
  change: number;
  status: CompareStatus;
}

export interface ReportCompare {
  monthA: string;
  monthB: string;
  expenseA: number;
  expenseB: number;
  expenseChange: number;
  expenseChangePercent: number;
  incomeA: number;
  incomeB: number;
  incomeChange: number;
  recurringA: number;
  recurringB: number;
  transactionCountA: number;
  transactionCountB: number;
  topCategoryA: string | null;
  topCategoryB: string | null;
  categories: CompareLine[];
  merchants: CompareLine[];
  summary: string;
}

export interface Highlights {
  month: string;
  topCategory: { name: string; amount: number; percent: number; changeVsPrevMonth: number } | null;
  topMerchant: { name: string; amount: number } | null;
  highestSpendDay: { date: string; amount: number } | null;
  largestTransaction: Transaction | null;
}

// ---- Automatic import (SMS + Email) ----
export type IngestionChannel = 'SMS' | 'EMAIL';

export type TransactionSource = 'MANUAL' | 'SMS' | 'EMAIL';

export interface IngestionRule {
  id: number;
  name: string;
  channel: IngestionChannel;
  senderMatch: string;
  amountRegex: string;
  merchantRegex?: string;
  debitKeywords: string;
  creditKeywords: string;
  ignoreKeywords: string;
  defaultCategoryId: number | null;
  defaultCategoryName?: string;
  active: boolean;
  seeded: boolean;
}

export interface AutoImportStatus {
  smsConfigured: boolean;
  smsRuleCount: number;
  lastSmsReceivedAt: string | null;

  emailConfigured: boolean;
  emailEnabled: boolean;
  emailAddress: string | null;
  emailPollIntervalMinutes: number;
  emailLastSyncAt: string | null;
  emailLastSyncResult: string | null;
  emailLastError: string | null;
  emailSyncInProgress: boolean;
  emailRuleCount: number;

  transactionsImported: number;
}

export type ProcessStatus =
  | 'CREATED'
  | 'UPGRADED'
  | 'DUPLICATE'
  | 'NO_RULE_MATCH'
  | 'NO_AMOUNT'
  | 'NOT_A_TRANSACTION'
  | 'ERROR';

export interface ProcessedMessageLog {
  id: number;
  channel: IngestionChannel;
  subject: string | null;
  sender: string;
  receivedAt: string | null;
  status: ProcessStatus;
  matchedRuleName: string | null;
  transactionId: number | null;
  detail: string | null;
  processedAt: string;
}
