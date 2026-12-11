import { useEffect, useRef, useState } from 'react';
import { Canal } from './canal.js';

/**
 * Abre o canal com o Gateway enquanto o componente estiver montado.
 * aoReceber(m) é chamado para cada mensagem; aoLigar() de cada vez que a ligação (re)abre.
 * Devolve { enviar, ligado }.
 */
export function useCanal(aoReceber, aoLigar) {
  const [ligado, setLigado] = useState(false);
  const canal = useRef(null);
  // guarda sempre a versão mais recente das funções, sem reabrir a ligação
  const receber = useRef(aoReceber);
  const ligar = useRef(aoLigar);
  receber.current = aoReceber;
  ligar.current = aoLigar;

  useEffect(() => {
    const c = new Canal({
      aoReceber: m => receber.current?.(m),
      aoLigar: () => ligar.current?.(),
      aoMudarEstado: setLigado,
    });
    canal.current = c;
    return () => c.fechar();
  }, []);

  const enviar = (acao, idPedido, dados) => canal.current?.enviar(acao, idPedido, dados);
  return { enviar, ligado };
}
