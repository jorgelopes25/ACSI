import { createContext, useCallback, useContext, useRef, useState } from 'react';

// Mensagens temporárias em baixo no ecrã ("toast"). Use: const aviso = useAviso(); aviso('Texto');
const Contexto = createContext(() => {});

export function AvisosProvider({ children }) {
  const [texto, setTexto] = useState('');
  const [visivel, setVisivel] = useState(false);
  const temporizador = useRef();

  const aviso = useCallback(t => {
    if (!t) return;
    setTexto(t);
    setVisivel(true);
    clearTimeout(temporizador.current);
    temporizador.current = setTimeout(() => setVisivel(false), 3200);
  }, []);

  return (
    <Contexto.Provider value={aviso}>
      {children}
      <div id="aviso-toast" className={visivel ? 'visivel' : ''} role="status" aria-live="polite">{texto}</div>
    </Contexto.Provider>
  );
}

export const useAviso = () => useContext(Contexto);
