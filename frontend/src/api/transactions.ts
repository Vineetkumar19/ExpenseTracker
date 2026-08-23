import { api } from './client';
import { Transaction } from '../types';

export interface TransactionFilters {
  merchant?: string;
  note?: string;
  categoryId?: number;
  paymentSource?: string;
  type?: 'DEBIT' | 'CREDIT';
  from?: string;
  to?: string;
  minAmount?: number;
  maxAmount?: number;
  recurring?: boolean;
  page?: number;
  size?: number;
  sort?: string;
}

export interface TransactionPayload extends Partial<Transaction> {
  /** Explicitly blank the category on update. */
  clearCategory?: boolean;
  /** Explicitly unlink from a recurring rule on update. */
  clearRecurring?: boolean;
}

export const TransactionsAPI = {
  list: (filters: TransactionFilters = {}) =>
    api.get<{ content: Transaction[]; totalElements: number; totalPages: number }>('/transactions', { params: filters }).then((r) => r.data),
  get: (id: number) => api.get<Transaction>(`/transactions/${id}`).then((r) => r.data),
  create: (payload: TransactionPayload) => api.post<Transaction>('/transactions', payload).then((r) => r.data),
  update: (id: number, payload: TransactionPayload) => api.put<Transaction>(`/transactions/${id}`, payload).then((r) => r.data),
  remove: (id: number) => api.delete(`/transactions/${id}`).then((r) => r.data),
};
