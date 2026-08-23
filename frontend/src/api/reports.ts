import { api } from './client';
import { ReportCompare } from '../types';

export const ReportsAPI = {
  /** Generates the month's PDF and hands it to the browser as a download. */
  downloadMonthly: async (year: number, month: number) => {
    const res = await api.get('/reports/monthly.pdf', {
      params: { year, month },
      responseType: 'blob',
      timeout: 60000,
    });
    const url = URL.createObjectURL(new Blob([res.data], { type: 'application/pdf' }));
    const link = document.createElement('a');
    link.href = url;
    link.download = `expense-report-${year}-${String(month).padStart(2, '0')}.pdf`;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    // Give the browser a moment to start the download before revoking.
    setTimeout(() => URL.revokeObjectURL(url), 4000);
  },

  /**
   * Compares two monthly PDF reports. Everything the comparison needs travels
   * inside the two files, so this keeps working even after the database is
   * reset and the months themselves are long gone.
   */
  compare: (fileA: File, fileB: File) => {
    const form = new FormData();
    form.append('fileA', fileA);
    form.append('fileB', fileB);
    return api
      .post<ReportCompare>('/reports/compare', form, {
        // Let the browser set the multipart boundary itself.
        headers: { 'Content-Type': undefined as unknown as string },
        timeout: 60000,
      })
      .then((r) => r.data);
  },
};
