import { api } from './client';
import { Category, PaymentSource } from '../types';

export const CategoriesAPI = {
  list: () => api.get<Category[]>('/categories').then((r) => r.data),
  create: (payload: Partial<Category>) => api.post<Category>('/categories', payload).then((r) => r.data),
  update: (id: number, payload: Partial<Category>) => api.put<Category>(`/categories/${id}`, payload).then((r) => r.data),
  remove: (id: number) => api.delete(`/categories/${id}`).then((r) => r.data),
};

export const PaymentSourcesAPI = {
  list: () => api.get<PaymentSource[]>('/payment-sources').then((r) => r.data),
  create: (payload: Partial<PaymentSource>) => api.post<PaymentSource>('/payment-sources', payload).then((r) => r.data),
  update: (id: number, payload: Partial<PaymentSource>) => api.put<PaymentSource>(`/payment-sources/${id}`, payload).then((r) => r.data),
  remove: (id: number) => api.delete(`/payment-sources/${id}`).then((r) => r.data),
};
