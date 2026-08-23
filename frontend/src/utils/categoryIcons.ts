// Maps category names (lowercase) to an emoji + pastel palette key used across the UI.
export const CATEGORY_ICON_MAP: Record<string, { emoji: string; palette: string }> = {
  food: { emoji: '🍴', palette: 'pink' },
  meals: { emoji: '🍴', palette: 'pink' },
  groceries: { emoji: '🛒', palette: 'orange' },
  travel: { emoji: '🚕', palette: 'blue' },
  transport: { emoji: '🚕', palette: 'blue' },
  shopping: { emoji: '🛍️', palette: 'red' },
  entertainment: { emoji: '🎬', palette: 'purple' },
  fun: { emoji: '🎉', palette: 'purple' },
  rent: { emoji: '🏠', palette: 'mint' },
  emi: { emoji: '🏦', palette: 'yellow' },
  loan: { emoji: '🏦', palette: 'yellow' },
  electricity: { emoji: '⚡', palette: 'yellow' },
  bills: { emoji: '🧾', palette: 'yellow' },
  wifi: { emoji: '📶', palette: 'blue' },
  recharge: { emoji: '📱', palette: 'blue' },
  health: { emoji: '🏥', palette: 'red' },
  salary: { emoji: '💼', palette: 'mint' },
  income: { emoji: '💰', palette: 'mint' },
  subscription: { emoji: '🔁', palette: 'purple' },
  other: { emoji: '✨', palette: 'grey' },
};

export function getCategoryVisual(name?: string) {
  if (!name) return { emoji: '✨', palette: 'grey' };
  const key = name.toLowerCase();
  return CATEGORY_ICON_MAP[key] || { emoji: '📄', palette: 'grey' };
}
