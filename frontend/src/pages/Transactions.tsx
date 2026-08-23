import { useCallback, useEffect, useMemo, useState } from 'react';
import { Search, Plus, Filter, ChevronLeft, ChevronRight, X } from 'lucide-react';
import { TransactionsAPI, TransactionFilters } from '../api/transactions';
import { Transaction } from '../types';
import TransactionRow from '../components/TransactionRow';
import TransactionFormModal from '../components/TransactionFormModal';
import EmptyState from '../components/ui/EmptyState';
import { useCategories, usePaymentSources } from '../hooks/useCategories';

const PAGE_SIZE = 15;

export default function Transactions() {
  const [searchInput, setSearchInput] = useState('');
  const [search, setSearch] = useState('');
  const [typeFilter, setTypeFilter] = useState<'ALL' | 'DEBIT' | 'CREDIT'>('ALL');
  const [categoryId, setCategoryId] = useState<number | ''>('');
  const [paymentSource, setPaymentSource] = useState('');
  const [showFilters, setShowFilters] = useState(false);
  const [page, setPage] = useState(0);
  const [items, setItems] = useState<Transaction[]>([]);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [showAdd, setShowAdd] = useState(false);
  const [editTxn, setEditTxn] = useState<Transaction | null>(null);

  const { categories } = useCategories();
  const { sources } = usePaymentSources();

  // Debounce typing so we aren't firing a request per keystroke.
  useEffect(() => {
    const t = setTimeout(() => setSearch(searchInput.trim()), 350);
    return () => clearTimeout(t);
  }, [searchInput]);

  // Any filter change resets to the first page. Page itself is part of the
  // filter object, so this single effect drives all fetching - the previous
  // version had two effects racing and fired two requests per change.
  useEffect(() => {
    setPage(0);
  }, [search, typeFilter, categoryId, paymentSource]);

  const filters: TransactionFilters = useMemo(() => ({
    merchant: search || undefined,
    type: typeFilter === 'ALL' ? undefined : typeFilter,
    categoryId: categoryId === '' ? undefined : Number(categoryId),
    paymentSource: paymentSource || undefined,
    page,
    size: PAGE_SIZE,
    sort: 'date,desc',
  }), [search, typeFilter, categoryId, paymentSource, page]);

  const load = useCallback(() => {
    let cancelled = false;
    setLoading(true);
    setError(null);
    TransactionsAPI.list(filters)
      .then((res) => {
        if (cancelled) return;
        setItems(res.content);
        setTotalPages(res.totalPages);
        setTotalElements(res.totalElements);
        // If a delete emptied the last page, step back a page.
        if (res.content.length === 0 && res.totalPages > 0 && page >= res.totalPages) {
          setPage(res.totalPages - 1);
        }
      })
      .catch((e) => { if (!cancelled) setError(e.message); })
      .finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, [filters, page]);

  useEffect(() => load(), [load]);

  async function handleDelete(id: number) {
    if (!window.confirm('Delete this transaction?')) return;
    try {
      await TransactionsAPI.remove(id);
      load();
    } catch (e: any) {
      setError(e.message || 'Could not delete the transaction.');
    }
  }

  const hasActiveFilters = categoryId !== '' || paymentSource !== '';

  return (
    <div>
      <div className="flex-between" style={{ marginBottom: 16, gap: 12, flexWrap: 'wrap' }}>
        <div style={{ position: 'relative', flex: 1, minWidth: 220 }}>
          <Search size={16} style={{ position: 'absolute', left: 14, top: 13, color: 'var(--muted)' }} />
          <input className="input" style={{ paddingLeft: 38 }} placeholder="Search merchant or note…"
                 value={searchInput} onChange={(e) => setSearchInput(e.target.value)} />
        </div>
        <div className="segmented">
          {(['ALL', 'DEBIT', 'CREDIT'] as const).map((t) => (
            <button key={t} className={typeFilter === t ? 'active' : ''} onClick={() => setTypeFilter(t)}>
              {t === 'ALL' ? 'All' : t === 'DEBIT' ? 'Expense' : 'Income'}
            </button>
          ))}
        </div>
        <button className={'btn btn-outline' + (hasActiveFilters ? ' has-filters' : '')}
                onClick={() => setShowFilters((v) => !v)}>
          <Filter size={15} /> Filters{hasActiveFilters ? ' (on)' : ''}
        </button>
        <button className="btn btn-primary" onClick={() => setShowAdd(true)}>
          <Plus size={16} /> Add
        </button>
      </div>

      {showFilters && (
        <div className="card-flat flex-gap-12" style={{ marginBottom: 16, flexWrap: 'wrap' }}>
          <select className="select" style={{ width: 190 }} value={categoryId}
                  onChange={(e) => setCategoryId(e.target.value === '' ? '' : Number(e.target.value))}>
            <option value="">All categories</option>
            {categories.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select>
          <select className="select" style={{ width: 190 }} value={paymentSource}
                  onChange={(e) => setPaymentSource(e.target.value)}>
            <option value="">All payment sources</option>
            {sources.map((s) => <option key={s.id} value={s.name}>{s.name}</option>)}
          </select>
          {hasActiveFilters && (
            <button className="btn btn-ghost btn-sm" onClick={() => { setCategoryId(''); setPaymentSource(''); }}>
              <X size={14} /> Clear
            </button>
          )}
        </div>
      )}

      <div className="card">
        {error && <div className="badge badge-danger" style={{ marginBottom: 12 }}>{error}</div>}
        {loading ? (
          <div className="flex-gap-8"><div className="spinner" /> Loading…</div>
        ) : items.length === 0 ? (
          <EmptyState title="No transactions found"
                      subtitle={search || hasActiveFilters
                        ? 'Try adjusting your search or filters.'
                        : 'Add your first transaction, or set up Auto-Import to pull them in from bank SMS.'} />
        ) : (
          <>
            <div className="muted" style={{ fontSize: 12.5, marginBottom: 8 }}>
              {totalElements} transaction{totalElements === 1 ? '' : 's'}
            </div>
            {items.map((t) => (
              <TransactionRow key={t.id} txn={t} onEdit={() => setEditTxn(t)} onDelete={() => handleDelete(t.id)} />
            ))}
          </>
        )}
      </div>

      {totalPages > 1 && (
        <div className="flex-gap-8 mt-16" style={{ justifyContent: 'center' }}>
          <button className="icon-btn" disabled={page === 0} onClick={() => setPage((p) => Math.max(0, p - 1))}>
            <ChevronLeft size={16} />
          </button>
          <span className="muted" style={{ fontSize: 13 }}>Page {page + 1} of {totalPages}</span>
          <button className="icon-btn" disabled={page >= totalPages - 1} onClick={() => setPage((p) => p + 1)}>
            <ChevronRight size={16} />
          </button>
        </div>
      )}

      {showAdd && <TransactionFormModal onClose={() => setShowAdd(false)} onSaved={load} />}
      {editTxn && <TransactionFormModal transaction={editTxn} onClose={() => setEditTxn(null)} onSaved={load} />}
    </div>
  );
}
