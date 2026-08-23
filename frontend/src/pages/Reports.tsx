import { useState } from 'react';
import { FileDown, ChevronLeft, ChevronRight, CheckCircle2 } from 'lucide-react';
import { ReportsAPI } from '../api/reports';
import { currentMonthStr, shiftMonth, monthLabel } from '../utils/format';

export default function Reports() {
  const [month, setMonth] = useState(currentMonthStr());
  const [downloading, setDownloading] = useState(false);
  const [done, setDone] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function handleDownload() {
    const [year, mo] = month.split('-').map(Number);
    setDownloading(true);
    setError(null);
    setDone(false);
    try {
      await ReportsAPI.downloadMonthly(year, mo);
      setDone(true);
    } catch (e: any) {
      setError(e.message || 'Failed to generate report');
    } finally {
      setDownloading(false);
    }
  }

  return (
    <div className="grid grid-2">
      <div className="card">
        <div className="section-title" style={{ marginBottom: 8 }}>Monthly PDF Report</div>
        <p className="muted" style={{ fontSize: 13.5, lineHeight: 1.6, marginBottom: 22 }}>
          Generates a clean, downloadable summary for personal record keeping: income, expenses,
          recurring commitments, category breakdown, top merchants and a month-over-month comparison.
        </p>

        <div className="flex-gap-8" style={{ marginBottom: 22 }}>
          <button className="icon-btn" onClick={() => setMonth(shiftMonth(month, -1))}><ChevronLeft size={16} /></button>
          <div style={{ fontWeight: 700, fontSize: 15, minWidth: 150, textAlign: 'center' }}>{monthLabel(month)}</div>
          <button className="icon-btn" onClick={() => setMonth(shiftMonth(month, 1))}><ChevronRight size={16} /></button>
        </div>

        <button className="btn btn-gradient" onClick={handleDownload} disabled={downloading}>
          <FileDown size={16} /> {downloading ? 'Generating…' : 'Download PDF Report'}
        </button>

        {done && (
          <div className="badge badge-success mt-16">
            <CheckCircle2 size={13} /> Report downloaded
          </div>
        )}
        {error && <div className="badge badge-danger mt-16">{error}</div>}
      </div>

      <div className="card-flat">
        <div className="section-title" style={{ marginBottom: 12 }}>What's in the report</div>
        {['Total income & expenses', 'Recurring commitments', 'Variable spending & remaining budget',
          'Expense-by-category chart', 'Monthly spending trend', 'Top spending category & merchants',
          'Full transaction list', 'Month-over-month comparison summary'].map((item) => (
          <div key={item} className="flex-gap-8" style={{ marginBottom: 10, fontSize: 13.5 }}>
            <CheckCircle2 size={15} color="var(--success)" /> {item}
          </div>
        ))}
      </div>
    </div>
  );
}
