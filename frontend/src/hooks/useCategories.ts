import { useEffect, useState, useCallback } from 'react';
import { Category, PaymentSource } from '../types';
import { CategoriesAPI, PaymentSourcesAPI } from '../api/categories';

export function useCategories() {
  const [categories, setCategories] = useState<Category[]>([]);
  const [loading, setLoading] = useState(true);

  const reload = useCallback(() => {
    setLoading(true);
    CategoriesAPI.list().then(setCategories).finally(() => setLoading(false));
  }, []);

  useEffect(() => { reload(); }, [reload]);

  return { categories, loading, reload };
}

export function usePaymentSources() {
  const [sources, setSources] = useState<PaymentSource[]>([]);
  const [loading, setLoading] = useState(true);

  const reload = useCallback(() => {
    setLoading(true);
    PaymentSourcesAPI.list().then(setSources).finally(() => setLoading(false));
  }, []);

  useEffect(() => { reload(); }, [reload]);

  return { sources, loading, reload };
}
