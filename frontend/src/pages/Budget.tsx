import { useCallback, useEffect, useState } from 'react';
import { ChevronLeft, ChevronRight, Save, Info } from 'lucide-react';
import { BudgetAPI } from '../api/budget';
import { AnalyticsAPI } from '../api/analytics';
import { currentMonthStr, shiftMonth, monthLabel, formatCurrency } from '../utils/format';
import BudgetProgress from '../components/BudgetProgress';

export default function BudgetPage() {
  const [month, setMonth] = useState(currentMonthStr());
  const [totalBudget, setTotalBudget] = useState('');
  const [recurringTotal, setRecurringTotal] = useState(0);
  const [variableSpent, setVariableSpent] = useState(0);
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [year, mo] = month.split('-').map(Number);

  const load = useCallback(() => {
    let cancelled = false;
    setLoading(true);
    setSaved(false);
    setError(null);

    // The dashboard is the single source of truth for both the committed
    // recurring figure and variable spend, so the two screens can no longer
    // disagree the way they did when this page computed its own totals.
    Promise.all([
      BudgetAPI.get(year, mo),
      AnalyticsAPI.dashboard(month),
    ])
      .then(([budget, dash]) => {
        if (cancelled) return;
        setTotalBudget(budget.totalBudget ? String(budget.totalBudget) : '');
        setRecurringTotal(dash.recurringCommitted);
        setVariableSpent(dash.variableSpent);
      })
      .catch((e) => { if (!cancelled) setError(e.message); })
      .finally(() => { if (!cancelled) setLoading(false); });

    return () => { cancelled = true; };
  }, [month, year, mo]);

  useEffect(() => load(), [load]);

  const total = Number(totalBudget) || 0;
  const variableAllowance = Math.max(0, total - recurringTotal);
  const variableRemaining = variableAllowance - variableSpent;
  const overspent = variableRemaining < 0;

  async function handleSave() {
    if (total < 0) {
      setError('Budget cannot be negative.');
      return;
    }
    setSaving(true);
    setError(null);
    try {
      await BudgetAPI.set(year, mo, { year, month: mo, totalBudget: total, recurringBudget: recurringTotal });
      setSaved(true);
    } catch (e: any) {
      setError(e.message || 'Could not save the budget.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <div>
      <div className="flex-gap-8" style={{ marginBottom: 18 }}>
        <button className="icon-btn" onClick={() => setMonth(shiftMonth(month, -1))}><ChevronLeft size={16} /></button>
        <div style={{ fontWeight: 700, fontSize: 15, minWidth: 150, textAlign: 'center' }}>{monthLabel(month)}</div>
        <button className="icon-btn" onClick={() => setMonth(shiftMonth(month, 1))}><ChevronRight size={16} /></button>
      </div>

      {error && <div className="badge badge-danger" style={{ marginBottom: 16 }}>{error}</div>}

      <div className="grid grid-2">
        <div className="card">
          <div className="section-title" style={{ marginBottom: 16 }}>Set Total Monthly Budget</div>
          <div className="field">
            <label>Total budget (₹)</label>
            <input className="input" type="number" min="0" step="100" placeholder="e.g. 60000"
                   value={totalBudget} onChange={(e) => setTotalBudget(e.target.value)} />
          </div>
          <div className="card-flat flex-gap-8" style={{ marginBottom: 16, alignItems: 'flex-start' }}>
            <Info size={15} color="var(--muted)" style={{ flexShrink: 0, marginTop: 2 }} />
            <div className="muted" style={{ fontSize: 12.5, lineHeight: 1.6 }}>
              Committed recurring is calculated live from your active recurring payments,
              normalised to a monthly figure (weekly items multiplied up, yearly divided down).
              Currently <strong>{formatCurrency(recurringTotal)}</strong>.
            </div>
          </div>
          <div className="flex-gap-8">
            <button className="btn btn-primary" onClick={handleSave} disabled={saving || loading}>
              <Save size={15} /> {saving ? 'Saving…' : 'Save Budget'}
            </button>
            {saved && <span className="badge badge-success">Saved</span>}
          </div>
        </div>

        <div className="card">
          <div className="section-title" style={{ marginBottom: 18 }}>Breakdown</div>
          <div className="flex-between" style={{ marginBottom: 10 }}>
            <span className="muted" style={{ fontSize: 13 }}>Total budget</span>
            <span style={{ fontWeight: 700 }}>{formatCurrency(total)}</span>
          </div>
          <div className="flex-between" style={{ marginBottom: 10 }}>
            <span className="muted" style={{ fontSize: 13 }}>Committed recurring</span>
            <span style={{ fontWeight: 700 }}>{formatCurrency(recurringTotal)}</span>
          </div>
          <div className="flex-between" style={{ marginBottom: 18 }}>
            <span className="muted" style={{ fontSize: 13 }}>Variable allowance</span>
            <span style={{ fontWeight: 700 }}>{formatCurrency(variableAllowance)}</span>
          </div>

          {total === 0 ? (
            <div className="muted" style={{ fontSize: 13 }}>
              Set a total budget above to see how much flexible spending you actually have.
            </div>
          ) : (
            <>
              <BudgetProgress label="Variable spent" spent={variableSpent} total={variableAllowance}
                              color={overspent ? 'var(--danger)' : 'var(--success)'} />
              <div className="flex-between mt-16">
                <span className="muted" style={{ fontSize: 13 }}>Spent {formatCurrency(variableSpent)}</span>
                <span style={{ fontWeight: 800, color: overspent ? 'var(--danger)' : 'var(--success)' }}>
                  {overspent
                    ? `${formatCurrency(Math.abs(variableRemaining))} over`
                    : `${formatCurrency(variableRemaining)} left`}
                </span>
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
