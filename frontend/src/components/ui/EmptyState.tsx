import { Inbox } from 'lucide-react';
import { ReactNode } from 'react';

export default function EmptyState({ title, subtitle, action }: { title: string; subtitle?: string; action?: ReactNode }) {
  return (
    <div className="empty-state">
      <Inbox size={36} />
      <div style={{ fontWeight: 700, fontSize: 15, color: 'var(--text)' }}>{title}</div>
      {subtitle && <div style={{ fontSize: 13, marginTop: 4 }}>{subtitle}</div>}
      {action && <div className="mt-16">{action}</div>}
    </div>
  );
}
