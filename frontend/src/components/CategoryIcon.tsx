import { getCategoryVisual } from '../utils/categoryIcons';

const PALETTE_BG: Record<string, string> = {
  pink: 'var(--cat-pink)', orange: 'var(--cat-orange)', purple: 'var(--cat-purple)',
  blue: 'var(--cat-blue)', mint: 'var(--cat-mint)', yellow: 'var(--cat-yellow)',
  red: 'var(--cat-red)', grey: 'var(--cat-grey)',
};

export default function CategoryIcon({ name, size = 38 }: { name?: string; size?: number }) {
  const { emoji, palette } = getCategoryVisual(name);
  return (
    <div className="cat-icon" style={{ background: PALETTE_BG[palette], width: size, height: size, fontSize: size * 0.42 }}>
      {emoji}
    </div>
  );
}
