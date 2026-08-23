import { api } from './client';

export interface BudgetAlert {
  id: number;
  thresholdPercent: number;
  enabled: boolean;
}

export const AlertsAPI = {
  list: () => api.get<BudgetAlert[]>('/alerts').then((r) => r.data),
  create: (payload: Partial<BudgetAlert>) => api.post<BudgetAlert>('/alerts', payload).then((r) => r.data),
  update: (id: number, payload: Partial<BudgetAlert>) => api.put<BudgetAlert>(`/alerts/${id}`, payload).then((r) => r.data),
  remove: (id: number) => api.delete(`/alerts/${id}`).then((r) => r.data),
};
