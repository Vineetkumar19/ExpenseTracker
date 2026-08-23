import { useState } from 'react';
import { Outlet, useLocation } from 'react-router-dom';
import Sidebar from './Sidebar';
import TransactionFormModal from '../TransactionFormModal';

const PAGE_META: Record<string, { title: string; subtitle: string }> = {
  '/': { title: 'Dashboard', subtitle: 'Your financial month at a glance' },
  '/transactions': { title: 'Transactions', subtitle: 'Every debit and credit, in one ledger' },
  '/recurring': { title: 'Recurring Payments', subtitle: 'Rent, EMIs, bills and other fixed commitments' },
  '/budget': { title: 'Budget', subtitle: 'Total budget vs. committed recurring spend' },
  '/analytics': { title: 'Analytics', subtitle: 'Monthly & yearly trends, comparisons and highlights' },
  '/reports': { title: 'Reports', subtitle: 'Download a monthly PDF report' },
  '/auto-import': { title: 'Auto-Import', subtitle: 'Pull transactions in automatically from bank SMS and email' },
  '/settings': { title: 'Settings', subtitle: 'Categories, payment sources and alert thresholds' },
};

export default function AppLayout() {
  const [showAdd, setShowAdd] = useState(false);
  const [refreshKey, setRefreshKey] = useState(0);
  const location = useLocation();
  const meta = PAGE_META[location.pathname] || { title: 'Paisa', subtitle: '' };

  return (
    <div className="app-shell">
      <Sidebar onAddTransaction={() => setShowAdd(true)} />
      <div className="main-area">
        <div className="topbar">
          <div>
            <h1>{meta.title}</h1>
            <div className="subtitle">{meta.subtitle}</div>
          </div>
        </div>
        <div className="page-content">
          {/* refreshKey remounts the active page after a global add, so the
              dashboard/ledger reflect the new transaction immediately. */}
          <Outlet key={refreshKey} />
        </div>
      </div>
      {showAdd && (
        <TransactionFormModal
          onClose={() => setShowAdd(false)}
          onSaved={() => setRefreshKey((k) => k + 1)}
        />
      )}
    </div>
  );
}
