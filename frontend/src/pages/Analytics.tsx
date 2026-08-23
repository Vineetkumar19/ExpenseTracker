import { useEffect, useState } from 'react';
import {
  ResponsiveContainer, BarChart, Bar, XAxis, YAxis, Tooltip, CartesianGrid,
  LineChart, Line, PieChart, Pie, Cell,
} from 'recharts';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import { AnalyticsAPI } from '../api/analytics';
import { MonthlyAnalytics, YearlyAnalytics, CompareResult } from '../types';
import { currentMonthStr, shiftMonth, monthLabel, formatCurrency } from '../utils/format';
import CategoryIcon from '../components/CategoryIcon';

const DONUT_COLORS = ['#F7C6D9', '#FBD9A8', '#DCCFF7', '#C6D8FC', '#C6F0DE', '#FBEAB0', '#F7CFCB', '#E4E5F1'];

type Tab = 'overview' | 'breakdown' | 'yearly' | 'compare';

export default function Analytics() {
  const [tab, setTab] = useState<Tab>('overview');
  const [month, setMonth] = useState(currentMonthStr());
  const [breakdownType, setBreakdownType] = useState<'DEBIT' | 'CREDIT'>('DEBIT');
  const [monthly, setMonthly] = useState<MonthlyAnalytics | null>(null);
  const [yearly, setYearly] = useState<YearlyAnalytics | null>(null);
  const [compareData, setCompareData] = useState<CompareResult | null>(null);
  const year = Number(month.split('-')[0]);

  useEffect(() => {
    AnalyticsAPI.monthly(month, breakdownType).then(setMonthly).catch(() => setMonthly(null));
  }, [month, breakdownType]);

  useEffect(() => {
    if (tab === 'yearly') AnalyticsAPI.yearly(year).then(setYearly).catch(() => setYearly(null));
  }, [tab, year]);

  useEffect(() => {
    if (tab === 'compare') AnalyticsAPI.compare(shiftMonth(month, -1), month).then(setCompareData).catch(() => setCompareData(null));
  }, [tab, month]);


  return (
    <div>
      <div className="flex-between" style={{ marginBottom: 18, flexWrap: 'wrap', gap: 12 }}>
        <div className="segmented">
          {(['overview', 'breakdown', 'yearly', 'compare'] as Tab[]).map((t) => (
            <button key={t} className={tab === t ? 'active' : ''} onClick={() => setTab(t)}>
              {t.charAt(0).toUpperCase() + t.slice(1)}
            </button>
          ))}
        </div>
        {tab !== 'yearly' && (
          <div className="flex-gap-8">
            <button className="icon-btn" onClick={() => setMonth(shiftMonth(month, -1))}><ChevronLeft size={16} /></button>
            <div style={{ fontWeight: 700, fontSize: 14, minWidth: 130, textAlign: 'center' }}>{monthLabel(month)}</div>
            <button className="icon-btn" onClick={() => setMonth(shiftMonth(month, 1))}><ChevronRight size={16} /></button>
          </div>
        )}
      </div>

      {tab === 'overview' && monthly && (
        <>
          <div className="grid grid-2">
            <div className="card stat-card">
              <div className="icon-badge" style={{ background: 'var(--danger-bg)' }}>💸</div>
              <div className="stat-label">Expense</div>
              <div className="stat-value" style={{ color: 'var(--danger)' }}>{formatCurrency(monthly.totalExpense)}</div>
            </div>
            <div className="card stat-card">
              <div className="icon-badge" style={{ background: 'var(--success-bg)' }}>💰</div>
              <div className="stat-label">Income</div>
              <div className="stat-value" style={{ color: 'var(--success)' }}>{formatCurrency(monthly.totalIncome)}</div>
            </div>
          </div>

          <div className="card mt-24">
            <div className="section-title" style={{ marginBottom: 18 }}>Daily Spending — {monthLabel(month)}</div>
            <ResponsiveContainer width="100%" height={260}>
              <LineChart data={monthly.dailySpending}>
                <CartesianGrid strokeDasharray="3 3" stroke="#EFF0F8" />
                <XAxis dataKey="date" tick={{ fontSize: 11, fill: '#8B8FA8' }} tickFormatter={(d) => d.slice(8)} />
                <YAxis tick={{ fontSize: 11, fill: '#8B8FA8' }} />
                <Tooltip content={<ChartTooltip />} />
                <Line type="monotone" dataKey="amount" stroke="#4C5FD5" strokeWidth={2.5} dot={false} />
              </LineChart>
            </ResponsiveContainer>
          </div>

          <div className="card mt-24">
            <div className="section-title" style={{ marginBottom: 18 }}>Top Merchants</div>
            {monthly.topMerchants.length === 0 ? (
              <div className="muted">No data yet.</div>
            ) : monthly.topMerchants.slice(0, 5).map((m) => (
              <div className="txn-row" key={m.merchant}>
                <span className="txn-name">{m.merchant}</span>
                <span className="txn-amount amt-out">{formatCurrency(m.total)}</span>
              </div>
            ))}
          </div>
        </>
      )}

      {tab === 'breakdown' && monthly && (
        <div className="card">
          <div className="segmented" style={{ marginBottom: 20 }}>
            <button className={breakdownType === 'DEBIT' ? 'active' : ''} onClick={() => setBreakdownType('DEBIT')}>Expense</button>
            <button className={breakdownType === 'CREDIT' ? 'active' : ''} onClick={() => setBreakdownType('CREDIT')}>Income</button>
          </div>
          {monthly.categoryTotals.length === 0 ? (
            <div className="muted">No {breakdownType === 'DEBIT' ? 'expenses' : 'income'} recorded this month.</div>
          ) : (
            <>
              <ResponsiveContainer width="100%" height={240}>
                <PieChart>
                  <Pie data={monthly.categoryTotals} dataKey="total" nameKey="categoryName" innerRadius={65} outerRadius={100} paddingAngle={2}>
                    {monthly.categoryTotals.map((_, i) => <Cell key={i} fill={DONUT_COLORS[i % DONUT_COLORS.length]} />)}
                  </Pie>
                  <Tooltip content={<ChartTooltip />} />
                </PieChart>
              </ResponsiveContainer>
              <div className="mt-16">
                {monthly.categoryTotals.map((c) => (
                  <div className="txn-row" key={c.categoryId}>
                    <div className="txn-left">
                      <CategoryIcon name={c.categoryName} size={32} />
                      <span className="txn-name">{c.percent}% &nbsp;{c.categoryName}</span>
                    </div>
                    <span className="txn-amount">{formatCurrency(c.total)}</span>
                  </div>
                ))}
              </div>
            </>
          )}
        </div>
      )}

      {tab === 'yearly' && yearly && (
        <>
          <div className="grid grid-4">
            <div className="card stat-card"><div className="stat-label">Total Income</div><div className="stat-value">{formatCurrency(yearly.totalIncome)}</div></div>
            <div className="card stat-card"><div className="stat-label">Total Expense</div><div className="stat-value">{formatCurrency(yearly.totalExpense)}</div></div>
            <div className="card stat-card"><div className="stat-label">Avg. Monthly Spend</div><div className="stat-value">{formatCurrency(yearly.averageMonthlySpend)}</div></div>
            <div className="card stat-card"><div className="stat-label">Highest-Spend Month</div><div className="stat-value" style={{ fontSize: 17 }}>{yearly.highestSpendMonth || '—'}</div></div>
          </div>

          <div className="card mt-24">
            <div className="section-title" style={{ marginBottom: 18 }}>Recurring vs Variable — {year}</div>
            <ResponsiveContainer width="100%" height={280}>
              <BarChart data={yearly.rows}>
                <CartesianGrid strokeDasharray="3 3" stroke="#EFF0F8" />
                <XAxis dataKey="month" tick={{ fontSize: 11, fill: '#8B8FA8' }} />
                <YAxis tick={{ fontSize: 11, fill: '#8B8FA8' }} />
                <Tooltip content={<ChartTooltip />} />
                <Bar dataKey="recurring" stackId="a" fill="#FBD9A8" radius={[0, 0, 0, 0]} name="Recurring" />
                <Bar dataKey="variable" stackId="a" fill="#F7C6D9" radius={[6, 6, 0, 0]} name="Variable" />
              </BarChart>
            </ResponsiveContainer>
          </div>

          <div className="card mt-24">
            <div className="section-title" style={{ marginBottom: 14 }}>Monthly Table</div>
            <div style={{ overflowX: 'auto' }}>
              <table className="table">
                <thead><tr><th>Month</th><th>Income</th><th>Recurring</th><th>Variable</th><th>Total Expense</th></tr></thead>
                <tbody>
                  {yearly.rows.map((r) => (
                    <tr key={r.month}>
                      <td>{r.month}</td><td>{formatCurrency(r.income)}</td><td>{formatCurrency(r.recurring)}</td>
                      <td>{formatCurrency(r.variable)}</td><td style={{ fontWeight: 700 }}>{formatCurrency(r.totalExpense)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </div>
        </>
      )}

      {tab === 'compare' && compareData && (
        <div className="card">
          <div className="section-title" style={{ marginBottom: 6 }}>{compareData.from} vs {compareData.to}</div>
          <p className="muted" style={{ fontSize: 13.5, lineHeight: 1.6, marginBottom: 18 }}>{compareData.summary}</p>
          <table className="table">
            <thead><tr><th>Category</th><th>{compareData.from}</th><th>{compareData.to}</th><th>Change</th></tr></thead>
            <tbody>
              {compareData.categories.map((c) => (
                <tr key={c.categoryName}>
                  <td>{c.categoryName}</td><td>{formatCurrency(c.from)}</td><td>{formatCurrency(c.to)}</td>
                  <td>
                    <span className={c.change > 0 ? 'badge badge-danger' : c.change < 0 ? 'badge badge-success' : 'badge badge-muted'}>
                      {c.change > 0 ? '+' : ''}{formatCurrency(c.change)}
                    </span>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}

function ChartTooltip({ active, payload, label }: any) {
  if (!active || !payload?.length) return null;
  return (
    <div className="tooltip-box">
      {label && <div>{label}</div>}
      {payload.map((p: any, i: number) => (
        <div key={i}>{p.name || p.dataKey}: {formatCurrency(p.value)}</div>
      ))}
    </div>
  );
}
