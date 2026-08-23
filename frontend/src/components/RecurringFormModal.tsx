import { useState } from 'react';
import Modal from './ui/Modal';
import { RecurringAPI } from '../api/recurring';
import { useCategories } from '../hooks/useCategories';
import { RecurringPayment, Frequency } from '../types';
import CategoryIcon from './CategoryIcon';

export default function RecurringFormModal({
  onClose, onSaved, item,
}: { onClose: () => void; onSaved?: () => void; item?: RecurringPayment }) {
  const isEdit = !!item;
  const { categories } = useCategories();
  const [name, setName] = useState(item?.name || '');
  const [amount, setAmount] = useState(item ? String(item.amount) : '');
  const [frequency, setFrequency] = useState<Frequency>(item?.frequency || 'MONTHLY');
  const [dueDay, setDueDay] = useState(item ? String(item.dueDay) : '1');
  const [categoryId, setCategoryId] = useState<number | null>(item?.categoryId ?? null);
  const [active, setActive] = useState(item?.active ?? true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!name.trim() || !amount || Number(amount) <= 0) { setError('Enter a name and valid amount'); return; }
    setSaving(true); setError(null);
    try {
      const payload = { name: name.trim(), amount: Number(amount), frequency, dueDay: Number(dueDay), categoryId, active };
      if (isEdit && item) await RecurringAPI.update(item.id, payload);
      else await RecurringAPI.create(payload);
      onSaved?.();
      onClose();
    } catch (err: any) {
      setError(err.message || 'Failed to save');
    } finally {
      setSaving(false);
    }
  }

  return (
    <Modal title={isEdit ? 'Edit Recurring Payment' : 'New Recurring Payment'} onClose={onClose}>
      <form onSubmit={handleSubmit}>
        <div className="field">
          <label>Name</label>
          <input className="input" placeholder="e.g. Home Rent" value={name} onChange={(e) => setName(e.target.value)} autoFocus />
        </div>
        <div className="input-row">
          <div className="field">
            <label>Amount (₹)</label>
            <input className="input" type="number" min="0" step="0.01" value={amount} onChange={(e) => setAmount(e.target.value)} />
          </div>
          <div className="field">
            <label>Frequency</label>
            <select className="select" value={frequency} onChange={(e) => setFrequency(e.target.value as Frequency)}>
              <option value="MONTHLY">Monthly</option>
              <option value="WEEKLY">Weekly</option>
              <option value="YEARLY">Yearly</option>
            </select>
          </div>
        </div>
        <div className="input-row">
          <div className="field">
            <label>Due day of month</label>
            <input className="input" type="number" min="1" max="31" value={dueDay} onChange={(e) => setDueDay(e.target.value)} />
          </div>
          <div className="field">
            <label>Active</label>
            <select className="select" value={active ? '1' : '0'} onChange={(e) => setActive(e.target.value === '1')}>
              <option value="1">Active</option>
              <option value="0">Inactive</option>
            </select>
          </div>
        </div>
        <div className="field">
          <label>Category</label>
          <div className="cat-select-grid">
            {categories.map((c) => (
              <button type="button" key={c.id} className={'cat-select-item' + (categoryId === c.id ? ' active' : '')}
                      onClick={() => setCategoryId(c.id)}>
                <CategoryIcon name={c.name} size={32} />
                {c.name}
              </button>
            ))}
          </div>
        </div>
        {error && <div className="badge badge-danger mt-8" style={{ marginBottom: 12 }}>{error}</div>}
        <button type="submit" className="btn btn-primary btn-block" disabled={saving}>
          {saving ? 'Saving…' : isEdit ? 'Save Changes' : 'Add Recurring Payment'}
        </button>
      </form>
    </Modal>
  );
}
