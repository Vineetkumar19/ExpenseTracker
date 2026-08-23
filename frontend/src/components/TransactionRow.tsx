import { useEffect, useRef, useState } from 'react';
import { MoreVertical, Trash2, Pencil, Smartphone, Mail } from 'lucide-react';
import { Transaction } from '../types';
import CategoryIcon from './CategoryIcon';
import { formatCurrency, formatDate } from '../utils/format';

export default function TransactionRow({
  txn, onEdit, onDelete,
}: { txn: Transaction; onEdit?: () => void; onDelete?: () => void }) {
  const [menuOpen, setMenuOpen] = useState(false);
  const wrapperRef = useRef<HTMLDivElement>(null);

  // Close on outside click / Escape instead of relying on mouseleave, which
  // left the menu stuck open on touch devices and when moving away quickly.
  useEffect(() => {
    if (!menuOpen) return;
    function onPointerDown(e: MouseEvent) {
      if (wrapperRef.current && !wrapperRef.current.contains(e.target as Node)) {
        setMenuOpen(false);
      }
    }
    function onKey(e: KeyboardEvent) {
      if (e.key === 'Escape') setMenuOpen(false);
    }
    document.addEventListener('mousedown', onPointerDown);
    document.addEventListener('keydown', onKey);
    return () => {
      document.removeEventListener('mousedown', onPointerDown);
      document.removeEventListener('keydown', onKey);
    };
  }, [menuOpen]);

  const autoIcon = txn.source === 'SMS'
    ? <Smartphone size={11} />
    : txn.source === 'EMAIL' ? <Mail size={11} /> : null;

  return (
    <div className="txn-row">
      <div className="txn-left">
        <CategoryIcon name={txn.categoryName} />
        <div style={{ minWidth: 0 }}>
          <div className="txn-name text-clip">
            {txn.merchant}
            {autoIcon && (
              <span className="badge badge-muted" style={{ marginLeft: 8, padding: '2px 7px' }}
                    title={`Imported automatically from ${txn.source === 'SMS' ? 'SMS' : 'email'}`}>
                {autoIcon} auto
              </span>
            )}
          </div>
          <div className="txn-sub text-clip">
            {formatDate(txn.date)} &middot; {txn.paymentSource}
            {txn.categoryName ? ` · ${txn.categoryName}` : ''}
            {txn.note ? ` · ${txn.note}` : ''}
          </div>
        </div>
      </div>
      <div className="flex-gap-12">
        <div className={'txn-amount ' + (txn.type === 'CREDIT' ? 'amt-in' : 'amt-out')}>
          {txn.type === 'CREDIT' ? '+' : '-'}{formatCurrency(txn.amount)}
        </div>
        {(onEdit || onDelete) && (
          <div style={{ position: 'relative' }} ref={wrapperRef}>
            <button className="icon-btn" aria-label="Transaction actions"
                    onClick={() => setMenuOpen((v) => !v)}>
              <MoreVertical size={15} />
            </button>
            {menuOpen && (
              <div className="card-flat"
                   style={{ position: 'absolute', right: 0, top: 40, zIndex: 20, padding: 6, minWidth: 132 }}>
                {onEdit && (
                  <button className="btn btn-ghost btn-block" style={{ justifyContent: 'flex-start' }}
                          onClick={() => { setMenuOpen(false); onEdit(); }}>
                    <Pencil size={14} /> Edit
                  </button>
                )}
                {onDelete && (
                  <button className="btn btn-ghost btn-block"
                          style={{ justifyContent: 'flex-start', color: 'var(--danger)' }}
                          onClick={() => { setMenuOpen(false); onDelete(); }}>
                    <Trash2 size={14} /> Delete
                  </button>
                )}
              </div>
            )}
          </div>
        )}
      </div>
    </div>
  );
}
