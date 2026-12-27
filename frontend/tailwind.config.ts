/** @type {import('tailwindcss').Config} */
export default {
  darkMode: 'class',
  content: ['./index.html', './src/**/*.{ts,tsx}'],
  theme: {
    extend: {
      colors: {
        navy: 'var(--bg-primary)',
        surface: 'var(--bg-surface)',
        elevated: 'var(--bg-elevated)',
        hover: 'var(--bg-hover)',
        border: 'var(--border-subtle)',
        'border-strong': 'var(--border-strong)',
        indigo: {
          DEFAULT: '#635BFF',
          hover: '#554CF0',
          soft: 'var(--accent-indigo-soft)',
        },
        cyan: {
          DEFAULT: '#22D3EE',
          soft: 'rgba(34, 211, 238, 0.12)',
        },
        emerald: {
          DEFAULT: '#10B981',
          soft: 'rgba(16, 185, 129, 0.12)',
        },
        amber: {
          DEFAULT: '#F59E0B',
          soft: 'rgba(245, 158, 11, 0.12)',
        },
        danger: {
          DEFAULT: '#F87171',
          soft: 'rgba(248, 113, 113, 0.12)',
        },
        text: {
          primary: 'var(--text-primary)',
          secondary: 'var(--text-secondary)',
          muted: 'var(--text-muted)',
        },
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'sans-serif'],
        mono: ['JetBrains Mono', 'ui-monospace', 'SFMono-Regular', 'monospace'],
      },
      boxShadow: {
        card: 'var(--shadow-card)',
        panel: '0 18px 45px rgba(2, 6, 23, 0.45)',
      },
    },
  },
  plugins: [],
};
