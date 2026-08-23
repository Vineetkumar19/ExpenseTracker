import { useEffect, useState } from 'react';
import Modal from './ui/Modal';
import CategoryIcon from './CategoryIcon';
import { useCategories, usePaymentSources } from '../hooks/useCategories';
import { TransactionsAPI } from '../api/transactions';
import { Transaction, TxnType } from '../types';

export default function TransactionFormModal({
  onClose, onSaved, transaction,
}: { onClose: () => void; onSaved?: () => void; transaction?: Transaction }) {
  const isEdit = !!transaction;
  const { categories } = useCategories();
  const { sources } = usePaymentSources();

  const [type, setType] = useState<TxnType>(transaction?.type || 'DEBIT');
  const [amount, setAmount] = useState(transaction ? String(transaction.amount) : '');
  const [merchant, setMerchant] = useState(transaction?.merchant || '');
  const [date, setDate] = useState(
    transaction?.date?.slice(0, 10) || new Date().toISOString().slice(0, 10)
  );
  const [categoryId, setCategoryId] = useState<number | null>(transaction?.categoryId ?? null);
  const [paymentSource, setPaymentSource] = useState(transaction?.paymentSource || '');
  const [note, setNote] = useState(transaction?.note || '');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const today = new Date().toISOString().slice(0, 10);

  useEffect(() => {
    if (!paymentSource && sources.length > 0) setPaymentSource(sources[0].name);
  }, [sources, paymentSource]);

  // Switching Expense/Income can orphan a selection that only applies to the
  // other direction, so drop it rather than submitting a mismatched category.
  const visibleCategories = categories.filter((c) => c.type === type || c.type === 'BOTH');
  useEffect(() => {
    if (categoryId !== null && !visibleCategories.some((c) => c.id === categoryId)) {
      setCategoryId(null);
    }
  }, [type, visibleCategories, categoryId]);

  async function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    const numericAmount = Number(amount);
    if (!amount || Number.isNaN(numericAmount) || numericAmount <= 0) {
      setError('Enter an amount greater than zero.');
      return;
    }
    if (!merchant.trim()) {
      setError('Enter a merchant or description.');
      return;
    }
    if (!paymentSource) {
      setError('Pick a payment source.');
      return;
    }
    if (date > today) {
      setError('The date cannot be in the future.');
      return;
    }

    setError(null);
    setSaving(true);
    try {
      const payload = {
        type,
        amount: numericAmount,
        merchant: merchant.trim(),
        date,
        categoryId,
        paymentSource,
        note: note.trim() || undefined,
        // On edit, a cleared field must be sent explicitly or the backend
        // (correctly) leaves the old value in place.
        ...(isEdit ? { clearCategory: categoryId === null, clearRecurring: false } : {}),
      };
      if (isEdit && transaction) {
        await TransactionsAPI.update(transaction.id, payload);
      } else {
        await TransactionsAPI.create(payload);
      }
      onSaved?.();
      onClose();
    } catch (err: any) {
      setError(err.message || 'Failed to save the transaction.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <Modal title={isEdit ? 'Edit Transaction' : 'New Transaction'} onClose={onClose}>
      <form onSubmit={handleSubmit}>
        <div className="segmented" style={{ marginBottom: 20 }}>
          <button type="button" className={type === 'DEBIT' ? 'active' : ''} onClick={() => setType('DEBIT')}>Expense</button>
          <button type="button" className={type === 'CREDIT' ? 'active' : ''} onClick={() => setType('CREDIT')}>Income</button>
        </div>

        <div className="field">
          <label>Amount (₹)</label>
          <input className="input" type="number" step="0.01" min="0" placeholder="0.00"
                 value={amount} onChange={(e) => setAmount(e.target.value)} autoFocus />
        </div>

        <div className="field">
          <label>Merchant / Description</label>
          <input className="input" placeholder="e.g. Swiggy, Rent, Salary" maxLength={160}
                 value={merchant} onChange={(e) => setMerchant(e.target.value)} />
        </div>

        <div className="input-row">
          <div className="field">
            <label>Date</label>
            <input className="input" type="date" max={today} value={date}
                   onChange={(e) => setDate(e.target.value)} />
          </div>
          <div className="field">
            <label>Payment Source</label>
            <select className="select" value={paymentSource} onChange={(e) => setPaymentSource(e.target.value)}>
              {sources.length === 0 && <option value="">No sources configured</option>}
              {sources.map((s) => <option key={s.id} value={s.name}>{s.name}</option>)}
            </select>
          </div>
        </div>

        <div className="field">
          <label>Category {categoryId !== null && (
            <button type="button" className="link-btn" style={{ marginLeft: 8, fontSize: 12 }}
                    onClick={() => setCategoryId(null)}>clear</button>
          )}</label>
          {visibleCategories.length === 0 ? (
            <div className="muted" style={{ fontSize: 13 }}>
              No {type === 'DEBIT' ? 'expense' : 'income'} categories yet — add some in Settings.
            </div>
          ) : (
            <div className="cat-select-grid">
              {visibleCategories.map((c) => (
                <button type="button" key={c.id}
                        className={'cat-select-item' + (categoryId === c.id ? ' active' : '')}
                        onClick={() => setCategoryId(c.id)}>
                  <CategoryIcon name={c.name} size={32} />
                  {c.name}
                </button>
              ))}
            </div>
          )}
        </div>

        <div className="field">
          <label>Note (optional)</label>
          <input className="input" placeholder="Add a personal note" maxLength={500}
                 value={note} onChange={(e) => setNote(e.target.value)} />
        </div>

        {error && <div className="badge badge-danger" style={{ marginBottom: 12 }}>{error}</div>}

        <button type="submit" className="btn btn-primary btn-block" disabled={saving}>
          {saving ? 'Saving…' : isEdit ? 'Save Changes' : 'Save Transaction'}
        </button>
      </form>
    </Modal>
  );
}
