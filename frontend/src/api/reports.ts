import { api } from './client';

export const ReportsAPI = {
  downloadMonthly: async (year: number, month: number) => {
    const res = await api.get(`/reports/monthly.pdf`, {
      params: { year, month },
      responseType: 'blob',
    });
    const url = window.URL.createObjectURL(new Blob([res.data], { type: 'application/pdf' }));
    const link = document.createElement('a');
    link.href = url;
    link.setAttribute('download', `expense-report-${year}-${String(month).padStart(2, '0')}.pdf`);
    document.body.appendChild(link);
    link.click();
    link.remove();
    window.URL.revokeObjectURL(url);
  },
};
