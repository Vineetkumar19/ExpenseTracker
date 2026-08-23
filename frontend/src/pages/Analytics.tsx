import { useEffect, useRef, useState } from 'react';
import {
  ResponsiveContainer, XAxis, YAxis, Tooltip, CartesianGrid,
  LineChart, Line, PieChart, Pie, Cell,
} from 'recharts';
import { ChevronLeft, ChevronRight, Upload, FileText, X, ArrowRight } from 'lucide-react';
import { AnalyticsAPI } from '../api/analytics';
import { ReportsAPI } from '../api/reports';
import { MonthlyAnalytics, ReportCompare, CompareLine } from '../types';
import { currentMonthStr, shiftMonth, monthLabel, formatCurrency } from '../utils/format';
import CategoryIcon from '../components/CategoryIcon';

const DONUT_COLORS = ['#F7C6D9', '#FBD9A8', '#DCCFF7', '#C6D8FC', '#C6F0DE', '#FBEAB0', '#F7CFCB', '#E4E5F1'];

/* The Yearly tab was removed deliberately: the hosted database is reset every
   month, so a 12-month view built from stored rows would always be empty or
   misleading. Cross-month analysis now lives in Compare, which reads the
   monthly PDF reports instead - those survive any database reset. */
type Tab = 'overview' | 'breakdown' | 'compare';
type Flow = 'DEBIT' | 'CREDIT';

export default function Analytics() {
  const [tab, setTab] = useState<Tab>('overview');
  const [month, setMonth] = useState(currentMonthStr());
  const [flow, setFlow] = useState<Flow>('DEBIT');
  const [monthly, setMonthly] = useState<MonthlyAnalytics | null>(null);

  useEffect(() => {
    AnalyticsAPI.monthly(month, flow).then(setMonthly).catch(() => setMonthly(null));
  }, [month, flow]);

  const isExpense = flow === 'DEBIT';
  const accent = isExpense ? 'var(--danger)' : 'var(--success)';
  const lineColor = isExpense ? '#F1685E' : '#23B584';

  return (
    <div>
      <div className="flex-between" style={{ marginBottom: 18, flexWrap: 'wrap', gap: 12 }}>
        <div className="segmented">
          {(['overview', 'breakdown', 'compare'] as Tab[]).map((t) => (
            <button key={t} className={tab === t ? 'active' : ''} onClick={() => setTab(t)}>
              {t.charAt(0).toUpperCase() + t.slice(1)}
            </button>
          ))}
        </div>
        {tab !== 'compare' && (
          <div className="flex-gap-8">
            <button className="icon-btn" onClick={() => setMonth(shiftMonth(month, -1))}><ChevronLeft size={16} /></button>
            <div style={{ fontWeight: 700, fontSize: 14, minWidth: 130, textAlign: 'center' }}>{monthLabel(month)}</div>
            <button className="icon-btn" onClick={() => setMonth(shiftMonth(month, 1))}><ChevronRight size={16} /></button>
          </div>
        )}
      </div>

      {tab === 'overview' && monthly && (
        <>
          {/* The two cards are the toggle - click one to switch what the chart
              below is showing, rather than only ever charting expenses. */}
          <div className="grid grid-2">
            <button
              type="button"
              onClick={() => setFlow('DEBIT')}
              className={'card stat-card flow-toggle' + (isExpense ? ' selected' : '')}
              aria-pressed={isExpense}
            >
              <div className="icon-badge" style={{ background: 'var(--danger-bg)' }}>💸</div>
              <div className="stat-label">Expense</div>
              <div className="stat-value" style={{ color: 'var(--danger)' }}>{formatCurrency(monthly.totalExpense)}</div>
            </button>
            <button
              type="button"
              onClick={() => setFlow('CREDIT')}
              className={'card stat-card flow-toggle' + (!isExpense ? ' selected' : '')}
              aria-pressed={!isExpense}
            >
              <div className="icon-badge" style={{ background: 'var(--success-bg)' }}>💰</div>
              <div className="stat-label">Income</div>
              <div className="stat-value" style={{ color: 'var(--success)' }}>{formatCurrency(monthly.totalIncome)}</div>
            </button>
          </div>

          <div className="card mt-24">
            <div className="section-title" style={{ marginBottom: 18 }}>
              Daily {isExpense ? 'Spending' : 'Income'} — {monthLabel(month)}
            </div>
            <ResponsiveContainer width="100%" height={260}>
              <LineChart data={monthly.dailySpending}>
                <CartesianGrid strokeDasharray="3 3" stroke="#EFF0F8" />
                <XAxis dataKey="date" tick={{ fontSize: 11, fill: '#8B8FA8' }} tickFormatter={(d) => d.slice(8)} />
                <YAxis tick={{ fontSize: 11, fill: '#8B8FA8' }} />
                <Tooltip content={<ChartTooltip />} />
                <Line type="monotone" dataKey="amount" stroke={lineColor} strokeWidth={2.5} dot={false}
                      name={isExpense ? 'Spent' : 'Received'} />
              </LineChart>
            </ResponsiveContainer>
          </div>

          <div className="card mt-24">
            <div className="section-title" style={{ marginBottom: 18 }}>
              {isExpense ? 'Top Merchants' : 'Top Sources'}
            </div>
            {monthly.topMerchants.length === 0 ? (
              <div className="muted">No {isExpense ? 'spending' : 'income'} recorded this month.</div>
            ) : monthly.topMerchants.slice(0, 5).map((m) => (
              <div className="txn-row" key={m.merchant}>
                <span className="txn-name">{m.merchant}</span>
                <span className="txn-amount" style={{ color: accent }}>{formatCurrency(m.total)}</span>
              </div>
            ))}
          </div>
        </>
      )}

      {tab === 'breakdown' && monthly && (
        <div className="card">
          <div className="segmented" style={{ marginBottom: 20 }}>
            <button className={isExpense ? 'active' : ''} onClick={() => setFlow('DEBIT')}>Expense</button>
            <button className={!isExpense ? 'active' : ''} onClick={() => setFlow('CREDIT')}>Income</button>
          </div>
          {monthly.categoryTotals.length === 0 ? (
            <div className="muted">No {isExpense ? 'expenses' : 'income'} recorded this month.</div>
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

      {tab === 'compare' && <ComparePanel />}
    </div>
  );
}

/* ------------------------------------------------------------------ compare */

function ComparePanel() {
  const [fileA, setFileA] = useState<File | null>(null);
  const [fileB, setFileB] = useState<File | null>(null);
  const [result, setResult] = useState<ReportCompare | null>(null);
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState<string | null>(null);

  const run = async () => {
    if (!fileA || !fileB) return;
    setBusy(true);
    setErr(null);
    setResult(null);
    try {
      setResult(await ReportsAPI.compare(fileA, fileB));
    } catch (e: any) {
      setErr(e.message || 'Could not compare those files.');
    } finally {
      setBusy(false);
    }
  };

  const reset = () => {
    setFileA(null);
    setFileB(null);
    setResult(null);
    setErr(null);
  };

  return (
    <>
      <div className="card">
        <div className="section-title" style={{ marginBottom: 4 }}>Compare two months</div>
        <p className="muted" style={{ fontSize: 13.5, lineHeight: 1.6, marginBottom: 18 }}>
          Upload two monthly PDF reports (download them from the Reports page) and they'll be
          compared side by side. The figures travel inside the PDFs themselves, so this keeps
          working even after the database is cleared at the end of a month.
        </p>

        <div className="grid grid-2" style={{ alignItems: 'stretch' }}>
          <FilePicker label="Earlier month" file={fileA} onPick={setFileA} />
          <FilePicker label="Later month" file={fileB} onPick={setFileB} />
        </div>

        <div className="flex-gap-8 mt-16" style={{ flexWrap: 'wrap' }}>
          <button className="btn btn-primary" onClick={run} disabled={!fileA || !fileB || busy}>
            {busy ? <><span className="spinner" /> Comparing…</> : <>Compare <ArrowRight size={16} /></>}
          </button>
          {(fileA || fileB || result) && (
            <button className="btn btn-ghost" onClick={reset} disabled={busy}>Clear</button>
          )}
        </div>

        {err && <div className="badge badge-danger mt-16" style={{ display: 'block', lineHeight: 1.6 }}>{err}</div>}
      </div>

      {result && <CompareResultView data={result} />}
    </>
  );
}

function FilePicker({ label, file, onPick }: { label: string; file: File | null; onPick: (f: File | null) => void }) {
  const inputRef = useRef<HTMLInputElement>(null);
  const [dragging, setDragging] = useState(false);

  const take = (f: File | undefined | null) => {
    if (!f) return;
    if (!f.name.toLowerCase().endsWith('.pdf')) return;
    onPick(f);
  };

  return (
    <div
      className={'dropzone' + (dragging ? ' dragging' : '') + (file ? ' filled' : '')}
      onClick={() => inputRef.current?.click()}
      onDragOver={(e) => { e.preventDefault(); setDragging(true); }}
      onDragLeave={() => setDragging(false)}
      onDrop={(e) => { e.preventDefault(); setDragging(false); take(e.dataTransfer.files?.[0]); }}
    >
      <input ref={inputRef} type="file" accept="application/pdf,.pdf"
             onChange={(e) => take(e.target.files?.[0])} />
      {file ? (
        <>
          <div className="flex-gap-8" style={{ justifyContent: 'center' }}>
            <FileText size={16} color="var(--success)" />
            <span className="dropzone-label text-clip" style={{ maxWidth: 220 }}>{file.name}</span>
            <button
              className="icon-btn"
              onClick={(e) => { e.stopPropagation(); onPick(null); }}
              aria-label={'Remove ' + file.name}
            ><X size={14} /></button>
          </div>
          <div className="dropzone-hint">{label}</div>
        </>
      ) : (
        <>
          <Upload size={18} color="var(--muted)" />
          <div className="dropzone-label" style={{ marginTop: 6 }}>{label}</div>
          <div className="dropzone-hint">Click to choose a report PDF, or drop it here</div>
        </>
      )}
    </div>
  );
}

function CompareResultView({ data }: { data: ReportCompare }) {
  const up = data.expenseChange > 0;
  return (
    <>
      <div className="card mt-24">
        <div className="section-title" style={{ marginBottom: 6 }}>{data.monthA} vs {data.monthB}</div>
        <p className="muted" style={{ fontSize: 13.5, lineHeight: 1.7, marginBottom: 18 }}>{data.summary}</p>

        <div className="kv-grid">
          <div className="kv-tile">
            <div className="kv-label">Total spend</div>
            <div className="kv-value" style={{ color: up ? 'var(--danger)' : 'var(--success)' }}>
              {up ? '+' : ''}{formatCurrency(data.expenseChange)}
            </div>
            <div className="kv-sub muted">
              {formatCurrency(data.expenseA)} → {formatCurrency(data.expenseB)}
              {data.expenseChangePercent !== 0 && ` (${data.expenseChangePercent > 0 ? '+' : ''}${data.expenseChangePercent}%)`}
            </div>
          </div>
          <div className="kv-tile">
            <div className="kv-label">Income</div>
            <div className="kv-value" style={{ color: data.incomeChange >= 0 ? 'var(--success)' : 'var(--danger)' }}>
              {data.incomeChange > 0 ? '+' : ''}{formatCurrency(data.incomeChange)}
            </div>
            <div className="kv-sub muted">{formatCurrency(data.incomeA)} → {formatCurrency(data.incomeB)}</div>
          </div>
          <div className="kv-tile">
            <div className="kv-label">Top category</div>
            <div className="kv-value" style={{ fontSize: 16 }}>{data.topCategoryB || '—'}</div>
            <div className="kv-sub muted">was {data.topCategoryA || '—'}</div>
          </div>
          <div className="kv-tile">
            <div className="kv-label">Transactions</div>
            <div className="kv-value">{data.transactionCountB}</div>
            <div className="kv-sub muted">was {data.transactionCountA}</div>
          </div>
        </div>
      </div>

      <CompareTable title="Category by category" lines={data.categories} data={data} />
      <CompareTable title="Merchant by merchant" lines={data.merchants} data={data} />
    </>
  );
}

function CompareTable({ title, lines, data }: { title: string; lines: CompareLine[]; data: ReportCompare }) {
  if (lines.length === 0) return null;
  const onlyB = lines.filter((l) => l.status === 'ONLY_B').map((l) => l.name);
  const onlyA = lines.filter((l) => l.status === 'ONLY_A').map((l) => l.name);

  return (
    <div className="card mt-24">
      <div className="section-title" style={{ marginBottom: 14 }}>{title}</div>
      <div style={{ overflowX: 'auto' }}>
        <table className="table">
          <thead>
            <tr><th>Name</th><th>{data.monthA}</th><th>{data.monthB}</th><th>Change</th></tr>
          </thead>
          <tbody>
            {lines.map((l) => (
              <tr key={l.name}>
                <td>
                  {l.name}
                  {l.status === 'ONLY_B' && <span className="chip chip-new" style={{ marginLeft: 8 }}>new</span>}
                  {l.status === 'ONLY_A' && <span className="chip chip-gone" style={{ marginLeft: 8 }}>stopped</span>}
                </td>
                <td>{formatCurrency(l.a)}</td>
                <td>{formatCurrency(l.b)}</td>
                <td>
                  <span className={l.change > 0 ? 'badge badge-danger' : l.change < 0 ? 'badge badge-success' : 'badge badge-muted'}>
                    {l.change > 0 ? '+' : ''}{formatCurrency(l.change)}
                  </span>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {(onlyB.length > 0 || onlyA.length > 0) && (
        <div className="mt-16">
          {onlyB.length > 0 && (
            <>
              <div className="muted" style={{ fontSize: 12.5, fontWeight: 600 }}>Only in {data.monthB}</div>
              <div className="chip-row">{onlyB.map((n) => <span className="chip chip-new" key={n}>{n}</span>)}</div>
            </>
          )}
          {onlyA.length > 0 && (
            <>
              <div className="muted" style={{ fontSize: 12.5, fontWeight: 600, marginTop: 12 }}>Only in {data.monthA}</div>
              <div className="chip-row">{onlyA.map((n) => <span className="chip chip-gone" key={n}>{n}</span>)}</div>
            </>
          )}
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
