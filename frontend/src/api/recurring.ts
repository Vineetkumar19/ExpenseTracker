import { api } from './client';
import { RecurringPayment } from '../types';

export const RecurringAPI = {
  list: () => api.get<RecurringPayment[]>('/recurring').then((r) => r.data),
  create: (payload: Partial<RecurringPayment>) => api.post<RecurringPayment>('/recurring', payload).then((r) => r.data),
  update: (id: number, payload: Partial<RecurringPayment>) => api.put<RecurringPayment>(`/recurring/${id}`, payload).then((r) => r.data),
  remove: (id: number) => api.delete(`/recurring/${id}`).then((r) => r.data),
};
