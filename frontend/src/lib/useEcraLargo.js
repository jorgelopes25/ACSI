import { useEffect, useState } from 'react';

/** true quando o ecrã tem pelo menos `largura` px (por omissão, o ponto em que a App passa a duas colunas). */
export function useEcraLargo(largura = 960) {
  const consulta = `(min-width: ${largura}px)`;
  const [largo, setLargo] = useState(() => matchMedia(consulta).matches);
  useEffect(() => {
    const mq = matchMedia(consulta);
    const mudar = () => setLargo(mq.matches);
    mq.addEventListener('change', mudar);
    return () => mq.removeEventListener('change', mudar);
  }, [consulta]);
  return largo;
}
