import Etiqueta from '../../componentes/Etiqueta.jsx';
import { hora } from '../../lib/formatos.js';
import { nomeParagem } from '../../lib/dados.js';

/** Detalhe de uma opção (parque + carreira): métricas principais e percurso. */
export default function Opcao({ o, comPercurso = true }) {
  return (
    <>
      <h3 className="opcao-titulo">
        {o.nomeParque}
        {o.estimada && <Etiqueta cor="aviso">Estimada</Etiqueta>}
        {o.acimaTempoMaximo && <Etiqueta cor="erro">Acima do tempo máximo</Etiqueta>}
      </h3>
      <div className="metrica">
        <div><b>{o.tempoTotalMin ?? '—'}<small>min</small></b><span>Tempo total</span></div>
        <div><b>{hora(o.chegadaEstimada)}</b><span>Chegada</span></div>
        <div><b>{o.vagasLivres}</b><span>Vagas livres</span></div>
      </div>
      <dl className="detalhe">
        <dt>Carreira</dt><dd>{o.carreira} · próxima partida {hora(o.proximaPartida)}</dd>
        <dt>Embarque</dt><dd>{nomeParagem(o.paragemEmbarque)}</dd>
        <dt>Saída</dt><dd>{nomeParagem(o.paragemSaida)}</dd>
        {comPercurso && (
          <>
            <dt>Percurso</dt>
            <dd>{o.tempoCarroMin} min de carro, {o.esperaMin} min de espera, {o.viagemMin} min de autocarro e {o.tempoPeMin} min a pé</dd>
          </>
        )}
      </dl>
    </>
  );
}
