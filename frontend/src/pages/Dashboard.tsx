import { useEffect, useState } from 'react';
import { ChevronLeft, ChevronRight, TrendingUp, TrendingDown, PiggyBank, Sparkles, Repeat } from 'lucide-react';
import { AnalyticsAPI } from '../api/analytics';
import { DashboardSummary, Highlights } from '../types';
import { currentMonthStr, shiftMonth, monthLabel, formatCurrency } from '../utils/format';
import StatCard from '../components/StatCard';
import BudgetProgress from '../components/BudgetProgress';
import TransactionRow from '../components/TransactionRow';
import CategoryIcon from '../components/CategoryIcon';
import EmptyState from '../components/ui/EmptyState';

export default function Dashboard() {
  const [month, setMonth] = useState(currentMonthStr());
  const [data, setData] = useState<DashboardSummary | null>(null);
  const [highlights, setHighlights] = useState<Highlights | null>(null);
  const [loading, setLoading] = useState(true);
  const [err, setErr] = useState<string | null>(null);

  useEffect(() => {
    setLoading(true);
    setErr(null);
    Promise.all([AnalyticsAPI.dashboard(month), AnalyticsAPI.highlights(month)])
      .then(([d, h]) => { setData(d); setHighlights(h); })
      .catch((e) => setErr(e.message))
      .finally(() => setLoading(false));
  }, [month]);

  if (loading && !data) return <div className="flex-gap-8"><div className="spinner" /> Loading dashboard…</div>;
  if (err) return <div className="badge badge-danger">{err} — is the backend running on :8080?</div>;
  if (!data) return null;

  const variablePct = data.variableAllowance > 0 ? Math.round((data.variableSpent / data.variableAllowance) * 100) : 0;

  return (
    <div>
      <div className="flex-between" style={{ marginBottom: 18 }}>
        <div className="flex-gap-8">
          <button className="icon-btn" onClick={() => setMonth(shiftMonth(month, -1))}><ChevronLeft size={16} /></button>
          <div style={{ fontWeight: 700, fontSize: 15, minWidth: 150, textAlign: 'center' }}>{monthLabel(month)}</div>
          <button className="icon-btn" onClick={() => setMonth(shiftMonth(month, 1))}><ChevronRight size={16} /></button>
        </div>
      </div>

      <div className="dashboard-hero">
        <div className="balance-card">
          <div className="label">Total Monthly Budget</div>
          <div className="amount">{formatCurrency(data.totalBudget)}</div>
          <div className="meta-row">
            <div><span className="meta-label">Recurring Cost</span><span className="meta-value">{formatCurrency(data.recurringCommitted)}</span></div>
            <div><span className="meta-label">Variable Allowance</span><span className="meta-value">{formatCurrency(data.variableAllowance)}</span></div>
            <div>
              <span className="meta-label">{data.variableRemaining < 0 ? 'Over Budget' : 'Remaining Balance'}</span>
              <span className="meta-value">{formatCurrency(Math.abs(data.variableRemaining))}</span>
            </div>
          </div>
        </div>
        <div className="card" style={{ background: 'transparent', boxShadow: 'none', padding: 0 }}>
          <div className="card" style={{ marginBottom: 16 }}>
            <BudgetProgress label="Remaining Balance" spent={data.variableSpent} total={data.variableAllowance}
                             color={data.variableRemaining < 0 || variablePct >= 90
                               ? 'var(--danger)' : variablePct >= 75 ? 'var(--warning)' : 'var(--success)'} />
            <div className="flex-between mt-16">
              <span className="muted" style={{ fontSize: 13 }}>Spent {formatCurrency(data.variableSpent)}</span>
              <span className="muted" style={{ fontSize: 13 }}>of {formatCurrency(data.variableAllowance)}</span>
            </div>
          </div>
          {highlights?.topCategory && (
            <div className="card">
              <div className="flex-gap-12">
                <CategoryIcon name={highlights.topCategory.name} size={44} />
                <div>
                  <div style={{ fontSize: 12, color: 'var(--muted)', fontWeight: 600 }}>Top spending category</div>
                  <div style={{ fontSize: 16, fontWeight: 800 }}>{highlights.topCategory.name} &middot; {formatCurrency(highlights.topCategory.amount)}</div>
                  <div style={{ fontSize: 12, color: highlights.topCategory.changeVsPrevMonth >= 0 ? 'var(--danger)' : 'var(--success)', fontWeight: 700, marginTop: 2 }}>
                    {highlights.topCategory.changeVsPrevMonth >= 0 ? '+' : ''}{highlights.topCategory.changeVsPrevMonth}% vs last month
                  </div>
                </div>
              </div>
            </div>
          )}
        </div>
      </div>

      <div className="grid grid-4 mt-24">
        <StatCard label="Income" value={formatCurrency(data.income)} icon={<TrendingUp size={18} color="var(--success)" />} iconBg="var(--success-bg)" />
        <StatCard label="Total Expense" value={formatCurrency(data.totalExpense)} icon={<TrendingDown size={18} color="var(--danger)" />} iconBg="var(--danger-bg)" />
        <StatCard label="Recurring Cost" value={formatCurrency(data.recurringCommitted)} icon={<Repeat size={18} color="var(--warning)" />} iconBg="var(--warning-bg)" />
        <StatCard
          label={data.variableRemaining < 0 ? 'Over Budget' : 'Remaining Balance'}
          value={formatCurrency(Math.abs(data.variableRemaining))}
          icon={<PiggyBank size={18} color={data.variableRemaining < 0 ? 'var(--danger)' : 'var(--primary)'} />}
          iconBg={data.variableRemaining < 0 ? 'var(--danger-bg)' : 'var(--primary-light)'} />
      </div>

      <div className="grid grid-2 mt-24">
        <div className="card">
          <div className="section-head">
            <div className="section-title">Upcoming Recurring</div>
            {data.upcomingRecurring.length > 0 && (
              <span className="muted" style={{ fontSize: 12.5 }}>{data.upcomingRecurring.length} item(s)</span>
            )}
          </div>
          {data.upcomingRecurring.length === 0 ? (
            <EmptyState title="No recurring payments yet" subtitle="Add rent, EMIs or subscriptions to see them here." />
          ) : (
            /* Scrolls in place - the whole list stays on the dashboard rather
               than sending you to another page to see the rest of it. */
            <div className="scroll-list">
              {data.upcomingRecurring.map((r) => (
                <div className="txn-row" key={r.id}>
                  <div className="txn-left">
                    <CategoryIcon name={r.categoryName} />
                    <div>
                      <div className="txn-name">{r.name}</div>
                      <div className="txn-sub">Due day {r.dueDay} &middot; {r.frequency.toLowerCase()}</div>
                    </div>
                  </div>
                  <div className="txn-amount amt-out">-{formatCurrency(r.amount)}</div>
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="card">
          <div className="section-head">
            <div className="section-title">Recent Transactions</div>
            {data.recentTransactions.length > 0 && (
              <span className="muted" style={{ fontSize: 12.5 }}>{data.recentTransactions.length} shown</span>
            )}
          </div>
          {data.recentTransactions.length === 0 ? (
            <EmptyState title="No transactions yet" subtitle="Add your first transaction to get started." />
          ) : (
            <div className="scroll-list">
              {data.recentTransactions.map((t) => <TransactionRow txn={t} key={t.id} />)}
            </div>
          )}
        </div>
      </div>

      {highlights?.largestTransaction && (
        <div className="card mt-24 flex-gap-12">
          <div className="icon-badge" style={{ background: 'var(--primary-light)' }}><Sparkles size={18} color="var(--primary)" /></div>
          <div>
            <div style={{ fontWeight: 700, fontSize: 14 }}>Largest transaction this month</div>
            <div className="muted" style={{ fontSize: 13, marginTop: 2 }}>
              {highlights.largestTransaction.merchant} — {formatCurrency(highlights.largestTransaction.amount)}
              {highlights.highestSpendDay && ` · Highest spend day: ${highlights.highestSpendDay.date} (${formatCurrency(highlights.highestSpendDay.amount)})`}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
