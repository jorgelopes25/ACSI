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

// Ícones das barras de navegação
export const IconeLista = () => (
  <svg {...base} strokeWidth="2"><path d="M9 6h11M9 12h11M9 18h11" /><circle cx="4.5" cy="6" r="1" /><circle cx="4.5" cy="12" r="1" /><circle cx="4.5" cy="18" r="1" /></svg>
);
export const IconeNovo = () => (
  <svg {...base} strokeWidth="2"><circle cx="12" cy="12" r="9" /><path d="M12 8v8M8 12h8" /></svg>
);
export const IconeBilhete = () => (
  <svg {...base} strokeWidth="2"><path d="M4 7a2 2 0 0 1 2-2h12a2 2 0 0 1 2 2v2.5a2.5 2.5 0 0 0 0 5V17a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-2.5a2.5 2.5 0 0 0 0-5z" /><path d="M14 5v14" strokeDasharray="2 2.5" /></svg>
);
export const IconeResumo = () => (
  <svg {...base} strokeWidth="2"><rect x="4" y="4" width="7" height="7" rx="1" /><rect x="13" y="4" width="7" height="4" rx="1" /><rect x="13" y="10" width="7" height="10" rx="1" /><rect x="4" y="13" width="7" height="7" rx="1" /></svg>
);
export const IconeZona = () => (
  <svg {...base} strokeWidth="2"><path d="M12 3l8.5 6.2-3.2 10.3H6.7L3.5 9.2z" /><path d="M9 12.5l6-3" /></svg>
);
export const IconeEvento = () => (
  <svg {...base} strokeWidth="2"><rect x="4" y="5" width="16" height="15" rx="2" /><path d="M4 10h16M9 3v4M15 3v4" /></svg>
);
export const IconePainel = () => (
  <svg {...base} strokeWidth="2"><rect x="3" y="4" width="18" height="12" rx="2" /><path d="M8 20h8M12 16v4" /></svg>
);
export const IconeSair = () => (
  <svg {...base} strokeWidth="2"><path d="M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3M10 16l-4-4 4-4M6 12h10" /></svg>
);
