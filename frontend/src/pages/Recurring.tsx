import { useEffect, useState } from 'react';
import { Plus } from 'lucide-react';
import { RecurringAPI } from '../api/recurring';
import { RecurringPayment } from '../types';
import RecurringFormModal from '../components/RecurringFormModal';
import CategoryIcon from '../components/CategoryIcon';
import EmptyState from '../components/ui/EmptyState';
import { formatCurrency } from '../utils/format';

export default function Recurring() {
  const [items, setItems] = useState<RecurringPayment[]>([]);
  const [loading, setLoading] = useState(true);
  const [showAdd, setShowAdd] = useState(false);
  const [editItem, setEditItem] = useState<RecurringPayment | null>(null);

  function load() {
    setLoading(true);
    RecurringAPI.list().then(setItems).finally(() => setLoading(false));
  }
  useEffect(load, []);

  const totalCommitted = items.filter((i) => i.active).reduce((s, i) => s + i.amount, 0);

  async function handleDelete(id: number) {
    if (!confirm('Remove this recurring payment?')) return;
    await RecurringAPI.remove(id);
    load();
  }

  async function toggleActive(item: RecurringPayment) {
    await RecurringAPI.update(item.id, { active: !item.active });
    load();
  }

  return (
    <div>
      <div className="flex-between mt-8" style={{ marginBottom: 18 }}>
        <div className="card-flat flex-gap-12" style={{ flex: 1, marginRight: 16 }}>
          <span className="muted" style={{ fontSize: 13 }}>Total active monthly commitment</span>
          <span style={{ fontWeight: 800, fontSize: 17, marginLeft: 'auto' }}>{formatCurrency(totalCommitted)}</span>
        </div>
        <button className="btn btn-primary" onClick={() => setShowAdd(true)}><Plus size={16} /> Add Recurring</button>
      </div>

      <div className="card">
        {loading ? (
          <div className="flex-gap-8"><div className="spinner" /> Loading…</div>
        ) : items.length === 0 ? (
          <EmptyState title="No recurring payments" subtitle="Add rent, EMIs, bills or subscriptions to track fixed commitments separately from variable spending." />
        ) : (
          items.map((r) => (
            <div className="txn-row" key={r.id}>
              <div className="txn-left">
                <CategoryIcon name={r.categoryName} />
                <div>
                  <div className="txn-name">{r.name}</div>
                  <div className="txn-sub">{r.frequency.charAt(0) + r.frequency.slice(1).toLowerCase()} &middot; due day {r.dueDay}</div>
                </div>
              </div>
              <div className="flex-gap-12">
                {!r.active && <span className="badge badge-muted">Inactive</span>}
                <div className="txn-amount amt-out">{formatCurrency(r.amount)}</div>
                <button className="btn btn-outline btn-sm" onClick={() => toggleActive(r)}>{r.active ? 'Pause' : 'Resume'}</button>
                <button className="btn btn-ghost btn-sm" onClick={() => setEditItem(r)}>Edit</button>
                <button className="btn btn-danger-ghost btn-sm" onClick={() => handleDelete(r.id)}>Delete</button>
              </div>
            </div>
          ))
        )}
      </div>

      {showAdd && <RecurringFormModal onClose={() => setShowAdd(false)} onSaved={load} />}
      {editItem && <RecurringFormModal item={editItem} onClose={() => setEditItem(null)} onSaved={load} />}
    </div>
  );
}
