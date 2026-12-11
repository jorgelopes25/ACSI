import { useState } from 'react';
import { useAviso } from '../../componentes/Avisos.jsx';
import { IconePino } from '../../componentes/Icones.jsx';
import SeletorPonto from '../../mapa/SeletorPonto.jsx';
import { DESTINOS_RAPIDOS, ORIGEM_POR_OMISSAO, ORIGENS } from '../../lib/dados.js';
import { chegadaIso, ehRotuloPonto, horaDaquiA, rotuloPonto } from '../../lib/formatos.js';
import { obterGps } from '../../lib/gps.js';
import { useApp } from './contexto.js';

/** UC1.1 Criar Pedido: destino (escrito, sugestão rápida ou ponto no mapa), origem, ocupantes e hora de chegada. */
export default function NovoPedido() {
  const { submeter, zonas } = useApp();
  const aviso = useAviso();
  const [destino, setDestino] = useState('');
  const [ponto, setPonto] = useState(null); // destino marcado no mapa
  const [mapaAberto, setMapaAberto] = useState(false);
  const [origem, setOrigem] = useState(ORIGEM_POR_OMISSAO);
  const [ocupantes, setOcupantes] = useState(1);
  const [chegada, setChegada] = useState(() => horaDaquiA(45));
  const [aEnviar, setAEnviar] = useState(false);

  function marcarPonto(p) {
    setPonto(p);
    if (p && (!destino.trim() || ehRotuloPonto(destino))) setDestino(rotuloPonto(p));
    if (!p && ehRotuloPonto(destino)) setDestino('');
  }

  // escrever outro destino à mão, ou escolher uma sugestão, desfaz o ponto marcado
  function escreverDestino(texto) {
    setDestino(texto);
    if (ponto && !ehRotuloPonto(texto)) setPonto(null);
  }

  async function enviar(ev) {
    ev.preventDefault();
    let coordsOrigem;
    if (origem === 'gps') {
      setAEnviar(true);
      coordsOrigem = await obterGps().catch(() => null);
      setAEnviar(false);
      if (!coordsOrigem) { // UC1.4 FA: localização indisponível → escolha manual
        aviso('Localização indisponível. Escolha a origem na lista.');
        setOrigem(ORIGEM_POR_OMISSAO);
        return;
      }
    } else {
      const [lat, lon] = origem.split(',').map(Number);
      coordsOrigem = { lat, lon };
    }
    submeter({ destino: destino.trim(), ocupantes, origem: coordsOrigem, horaChegadaPrevista: chegadaIso(chegada), destinoCoordenadas: ponto });
  }

  return (
    <form className="cartao" onSubmit={enviar}>
      <h2>Para onde vai?</h2>

      <label htmlFor="destino">Destino</label>
      <input id="destino" value={destino} onChange={e => escreverDestino(e.target.value)}
             placeholder="Morada ou ponto de interesse" autoComplete="off" required />
      <div className="chips">
        {DESTINOS_RAPIDOS.map(d => (
          <button key={d} type="button" className="chip" onClick={() => escreverDestino(d)}>{d}</button>
        ))}
      </div>

      <div className="mapa-barra">
        <button type="button" className="sec" aria-expanded={mapaAberto} onClick={() => setMapaAberto(!mapaAberto)}>
          <IconePino /> {mapaAberto ? 'Esconder o mapa' : 'Marcar no mapa'}
        </button>
        {ponto && (
          <span className="nota">
            Destino marcado no mapa. <button type="button" className="ligacao-texto" onClick={() => marcarPonto(null)}>Remover</button>
          </span>
        )}
      </div>
      {mapaAberto && (
        <>
          <SeletorPonto valor={ponto} aoMudar={marcarPonto} zonas={zonas} />
          <p className="nota">Toque no mapa para marcar o destino; pode arrastar o pino para o acertar.
            As áreas a azul são as zonas de acesso restrito, onde o Park&amp;Ride se aplica.</p>
        </>
      )}

      <label htmlFor="origem">Origem</label>
      <select id="origem" value={origem} onChange={e => setOrigem(e.target.value)}>
        {ORIGENS.map(o => <option key={o.valor} value={o.valor}>{o.nome}</option>)}
      </select>
      <p className="nota">A localização só é usada neste pedido e é apagada quando o encerrar.</p>

      <div className="linha2">
        <div>
          <label>Ocupantes, com o condutor</label>
          <div className="stepper">
            {/* RN01: entre 1 e 9 ocupantes */}
            <button type="button" className="sec" aria-label="Menos um ocupante" onClick={() => setOcupantes(Math.max(1, ocupantes - 1))}>−</button>
            <output>{ocupantes}</output>
            <button type="button" className="sec" aria-label="Mais um ocupante" onClick={() => setOcupantes(Math.min(9, ocupantes + 1))}>+</button>
          </div>
        </div>
        <div>
          <label htmlFor="chegada">Chegada prevista</label>
          <input id="chegada" type="time" value={chegada} onChange={e => setChegada(e.target.value)} />
        </div>
      </div>

      <button className="bloco" style={{ marginTop: 20 }} type="submit" disabled={aEnviar}>
        {aEnviar ? 'A obter a localização…' : 'Pedir proposta'}
      </button>
    </form>
  );
}
