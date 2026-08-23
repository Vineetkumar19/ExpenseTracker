import { ReactNode } from 'react';
import { ArrowUpRight, ArrowDownRight } from 'lucide-react';

export default function StatCard({
  label, value, icon, iconBg, delta, deltaDirection,
}: {
  label: string;
  value: string;
  icon: ReactNode;
  iconBg: string;
  delta?: string;
  deltaDirection?: 'up' | 'down';
}) {
  return (
    <div className="card stat-card">
      <div className="icon-badge" style={{ background: iconBg }}>{icon}</div>
      <div className="stat-label">{label}</div>
      <div className="stat-value">{value}</div>
      {delta && (
        <span className={'stat-delta ' + (deltaDirection === 'down' ? 'delta-down' : 'delta-up')}>
          {deltaDirection === 'down' ? <ArrowDownRight size={13} /> : <ArrowUpRight size={13} />}
          {delta}
        </span>
      )}
    </div>
  );
}
