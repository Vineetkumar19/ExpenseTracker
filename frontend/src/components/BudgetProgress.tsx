export default function BudgetProgress({
  label, spent, total, color = 'var(--primary)',
}: { label: string; spent: number; total: number; color?: string }) {
  const pct = total > 0 ? Math.min(100, Math.round((spent / total) * 100)) : 0;
  return (
    <div>
      <div className="flex-between" style={{ marginBottom: 8 }}>
        <span style={{ fontSize: 13, fontWeight: 600, color: 'var(--muted)' }}>{label}</span>
        <span style={{ fontSize: 13, fontWeight: 700 }}>{pct}%</span>
      </div>
      <div className="progress-track">
        <div className="progress-fill" style={{ width: `${pct}%`, background: color }} />
      </div>
    </div>
  );
}
