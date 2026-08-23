import { api } from './client';
import { Budget } from '../types';

export const BudgetAPI = {
  /** Returns a zero-valued budget when none is set - never 404s. */
  get: (year: number, month: number) =>
    api.get<Budget>(`/budgets/${year}/${month}`).then((r) => r.data),
  set: (year: number, month: number, payload: Budget) =>
    api.put<Budget>(`/budgets/${year}/${month}`, payload).then((r) => r.data),
};
