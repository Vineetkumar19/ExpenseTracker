import { api } from './client';
import { AutoImportStatus, IngestionRule, ProcessedMessageLog } from '../types';

export const AutoImportAPI = {
  status: () => api.get<AutoImportStatus>('/auto-import/status').then((r) => r.data),
  runEmailSync: () => api.post<{ result: string }>('/auto-import/email/run').then((r) => r.data),
  log: (limit = 40) =>
    api.get<ProcessedMessageLog[]>('/auto-import/log', { params: { limit } }).then((r) => r.data),
};

export const IngestionRulesAPI = {
  list: () => api.get<IngestionRule[]>('/ingestion-rules').then((r) => r.data),
  create: (payload: Partial<IngestionRule>) =>
    api.post<IngestionRule>('/ingestion-rules', payload).then((r) => r.data),
  update: (id: number, payload: Partial<IngestionRule>) =>
    api.put<IngestionRule>(`/ingestion-rules/${id}`, payload).then((r) => r.data),
  remove: (id: number) => api.delete(`/ingestion-rules/${id}`).then((r) => r.data),
};
