import { useEffect, useState } from 'react';
import { Plus, Trash2, Bell } from 'lucide-react';
import { useCategories, usePaymentSources } from '../hooks/useCategories';
import { CategoriesAPI, PaymentSourcesAPI } from '../api/categories';
import { AlertsAPI, BudgetAlert } from '../api/alerts';
import CategoryIcon from '../components/CategoryIcon';

export default function Settings() {
  const { categories, reload: reloadCategories } = useCategories();
  const { sources, reload: reloadSources } = usePaymentSources();
  const [newCategory, setNewCategory] = useState('');
  const [newCategoryType, setNewCategoryType] = useState<'DEBIT' | 'CREDIT' | 'BOTH'>('DEBIT');
  const [newSource, setNewSource] = useState('');
  const [alerts, setAlerts] = useState<BudgetAlert[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  function loadAlerts() {
    AlertsAPI.list().then(setAlerts).catch(() => setAlerts([]));
  }
  useEffect(loadAlerts, []);

  async function run(action: () => Promise<unknown>, after: () => void) {
    setBusy(true);
    setError(null);
    try {
      await action();
      after();
    } catch (e: any) {
      setError(e.message || 'Something went wrong.');
    } finally {
      setBusy(false);
    }
  }

  function addCategory() {
    if (!newCategory.trim()) return;
    run(
      () => CategoriesAPI.create({ name: newCategory.trim(), type: newCategoryType, active: true }),
      () => { setNewCategory(''); reloadCategories(); },
    );
  }

  function deleteCategory(id: number, name: string) {
    if (!window.confirm(
      `Delete "${name}"?\n\nTransactions in this category are kept — they just become uncategorised.`
    )) return;
    run(() => CategoriesAPI.remove(id), reloadCategories);
  }

  function addSource() {
    if (!newSource.trim()) return;
    run(
      () => PaymentSourcesAPI.create({ name: newSource.trim(), active: true }),
      () => { setNewSource(''); reloadSources(); },
    );
  }

  function deleteSource(id: number, name: string) {
    if (!window.confirm(
      `Remove "${name}"?\n\nIt disappears from the picker; past transactions keep the label.`
    )) return;
    run(() => PaymentSourcesAPI.remove(id), reloadSources);
  }

  function toggleAlert(pct: number, existing: BudgetAlert | undefined) {
    run(
      () => existing
        ? AlertsAPI.update(existing.id, { enabled: !existing.enabled })
        : AlertsAPI.create({ thresholdPercent: pct, enabled: true }),
      loadAlerts,
    );
  }

  return (
    <div className="grid grid-2">
      {error && (
        <div className="badge badge-danger" style={{ gridColumn: '1 / -1' }}>{error}</div>
      )}

      <div className="card">
        <div className="section-title" style={{ marginBottom: 16 }}>Categories</div>
        <div className="flex-gap-8" style={{ marginBottom: 16 }}>
          <input className="input" placeholder="New category name" value={newCategory}
                 onChange={(e) => setNewCategory(e.target.value)}
                 onKeyDown={(e) => { if (e.key === 'Enter') addCategory(); }} />
          <select className="select" style={{ width: 130 }} value={newCategoryType}
                  onChange={(e) => setNewCategoryType(e.target.value as any)}>
            <option value="DEBIT">Expense</option>
            <option value="CREDIT">Income</option>
            <option value="BOTH">Both</option>
          </select>
          <button className="icon-btn" onClick={addCategory} disabled={busy} title="Add category">
            <Plus size={16} />
          </button>
        </div>
        {categories.length === 0
          ? <div className="muted" style={{ fontSize: 13 }}>No categories yet.</div>
          : categories.map((c) => (
            <div className="txn-row" key={c.id}>
              <div className="txn-left">
                <CategoryIcon name={c.name} size={32} />
                <span className="txn-name">{c.name}</span>
              </div>
              <div className="flex-gap-8">
                <span className="badge badge-muted">
                  {c.type === 'BOTH' ? 'Both' : c.type === 'DEBIT' ? 'Expense' : 'Income'}
                </span>
                <button className="icon-btn" disabled={busy}
                        onClick={() => deleteCategory(c.id, c.name)} title="Delete">
                  <Trash2 size={14} />
                </button>
              </div>
            </div>
          ))}
      </div>

      <div className="card">
        <div className="section-title" style={{ marginBottom: 16 }}>Payment Sources</div>
        <div className="flex-gap-8" style={{ marginBottom: 16 }}>
          <input className="input" placeholder="e.g. Google Pay, PhonePe, slice" value={newSource}
                 onChange={(e) => setNewSource(e.target.value)}
                 onKeyDown={(e) => { if (e.key === 'Enter') addSource(); }} />
          <button className="icon-btn" onClick={addSource} disabled={busy} title="Add payment source">
            <Plus size={16} />
          </button>
        </div>
        {sources.length === 0
          ? <div className="muted" style={{ fontSize: 13 }}>No payment sources yet.</div>
          : sources.map((s) => (
            <div className="txn-row" key={s.id}>
              <span className="txn-name">{s.name}</span>
              <button className="icon-btn" disabled={busy}
                      onClick={() => deleteSource(s.id, s.name)} title="Remove">
                <Trash2 size={14} />
              </button>
            </div>
          ))}
      </div>

      <div className="card" style={{ gridColumn: '1 / -1' }}>
        <div className="section-title" style={{ marginBottom: 6 }}>
          <Bell size={15} style={{ verticalAlign: -2, marginRight: 6 }} />
          Budget Alert Thresholds
        </div>
        <p className="muted" style={{ fontSize: 13, marginBottom: 16 }}>
          Warn me when variable spending crosses these percentages of the variable budget.
        </p>
        <div className="flex-gap-8" style={{ flexWrap: 'wrap' }}>
          {[50, 75, 90, 100].map((pct) => {
            const existing = alerts.find((a) => a.thresholdPercent === pct);
            return (
              <button key={pct} className={'chip' + (existing?.enabled ? ' active' : '')}
                      disabled={busy} onClick={() => toggleAlert(pct, existing)}>
                {pct}%
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
}
