import { NavLink } from 'react-router-dom';
import {
  LayoutGrid, Receipt, Repeat, Wallet, BarChart3, FileDown,
  Settings, Plus, IndianRupee, Zap,
} from 'lucide-react';

const NAV_ITEMS = [
  { to: '/', label: 'Dashboard', icon: LayoutGrid, end: true },
  { to: '/transactions', label: 'Transactions', icon: Receipt },
  { to: '/recurring', label: 'Recurring Payments', icon: Repeat },
  { to: '/budget', label: 'Budget', icon: Wallet },
  { to: '/analytics', label: 'Analytics', icon: BarChart3 },
  { to: '/reports', label: 'Reports', icon: FileDown },
  { to: '/auto-import', label: 'Auto-Import', icon: Zap },
  { to: '/settings', label: 'Settings', icon: Settings },
];

export default function Sidebar({ onAddTransaction }: { onAddTransaction: () => void }) {
  return (
    <aside className="sidebar">
      <div className="brand">
        <div className="brand-mark"><IndianRupee size={18} /></div>
        <div>
          <div className="brand-name">Paisa</div>
          <div className="brand-sub">UPI Expense Tracker</div>
        </div>
      </div>

      <button className="nav-add-btn" onClick={onAddTransaction}>
        <Plus size={18} /> Add Transaction
      </button>

      <nav className="nav-list">
        {NAV_ITEMS.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            end={item.end}
            className={({ isActive }) => 'nav-item' + (isActive ? ' active' : '')}
          >
            <item.icon size={18} />
            {item.label}
          </NavLink>
        ))}
      </nav>
    </aside>
  );
}
