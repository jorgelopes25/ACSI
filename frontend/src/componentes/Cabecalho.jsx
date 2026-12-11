import { Link } from 'react-router-dom';
import { IconeVoltar, Logotipo } from './Icones.jsx';

/**
 * Barra superior de todas as páginas.
 * - subtitulo: linha pequena por cima do título
 * - ligado: true/false mostra o estado da ligação ao Gateway; undefined esconde-o
 * - aoVoltar: se existir, mostra o botão de voltar
 */
export default function Cabecalho({ titulo, subtitulo, inicio = '/', ligado, aoVoltar }) {
  return (
    <header className="topo">
      {aoVoltar && (
        <button className="voltar" onClick={aoVoltar} aria-label="Voltar"><IconeVoltar /></button>
      )}
      <Link className="marca" to={inicio}>
        <Logotipo />
        <span><small>{subtitulo}</small>{titulo}</span>
      </Link>
      {ligado !== undefined && (
        <span className={`ligacao ${ligado ? '' : 'off'}`} role="status">{ligado ? 'ligado' : 'sem ligação'}</span>
      )}
    </header>
  );
}
