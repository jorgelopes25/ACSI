import { useEffect } from 'react';

/** Janela por cima da página: folha inferior no telemóvel, janela centrada em ecrãs largos. Esc fecha. */
export default function Modal({ aberto, aoFechar, titulo, children }) {
  useEffect(() => {
    if (!aberto) return;
    const tecla = e => { if (e.key === 'Escape') aoFechar?.(); };
    addEventListener('keydown', tecla);
    return () => removeEventListener('keydown', tecla);
  }, [aberto, aoFechar]);

  if (!aberto) return null;
  return (
    <div className="modal" role="dialog" aria-modal="true" aria-label={titulo}
         onClick={e => { if (e.target === e.currentTarget) aoFechar?.(); }}>
      <div className="folha">
        {titulo && <h2>{titulo}</h2>}
        {children}
      </div>
    </div>
  );
}
