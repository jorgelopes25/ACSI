// Ícones em SVG (traço), para não depender de bibliotecas de ícones.
const base = { viewBox: '0 0 24 24', fill: 'none', stroke: 'currentColor', strokeLinecap: 'round', strokeLinejoin: 'round', 'aria-hidden': true };

export const IconeVoltar = () => <svg {...base} strokeWidth="2.2"><path d="M15 5l-7 7 7 7" /></svg>;
export const IconeMais = () => <svg {...base} strokeWidth="2.4"><path d="M12 5v14M5 12h14" /></svg>;
export const IconePino = () => (
  <svg {...base} strokeWidth="2"><path d="M12 21s-7-6.2-7-11.5a7 7 0 0 1 14 0C19 14.8 12 21 12 21z" /><circle cx="12" cy="9.5" r="2.5" /></svg>
);

/** Logótipo: pentágono amarelo com "P". */
export const Logotipo = () => (
  <svg viewBox="0 0 32 32" aria-hidden="true">
    <path d="M16 3l12 8.7-4.6 14.3H8.6L4 11.7z" fill="none" stroke="#f3b62b" strokeWidth="2.5" strokeLinejoin="round" />
    <text x="16" y="21.5" fontFamily="Arial,Helvetica,sans-serif" fontSize="12" fontWeight="700" fill="#fff" textAnchor="middle">P</text>
  </svg>
);
