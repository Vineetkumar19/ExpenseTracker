import { api } from './client';
import { DashboardSummary, MonthlyAnalytics, YearlyAnalytics, CompareResult, Highlights } from '../types';

export const AnalyticsAPI = {
  dashboard: (month: string) => api.get<DashboardSummary>('/dashboard', { params: { month } }).then((r) => r.data),
  monthly: (month: string, type: 'DEBIT' | 'CREDIT' = 'DEBIT') => api.get<MonthlyAnalytics>('/analytics/categories', { params: { month, type } }).then((r) => r.data),
  yearly: (year: number) => api.get<YearlyAnalytics>('/analytics/yearly', { params: { year } }).then((r) => r.data),
  compare: (from: string, to: string) => api.get<CompareResult>('/analytics/compare', { params: { from, to } }).then((r) => r.data),
  highlights: (month: string) => api.get<Highlights>('/analytics/highlights', { params: { month } }).then((r) => r.data),
};
