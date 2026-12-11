import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import Cabecalho from '../../componentes/Cabecalho.jsx';
import Qr from '../../componentes/Qr.jsx';
import { PARAGENS_COM_QR } from '../../lib/dados.js';

/** Painel de demonstração (fora do sistema): falhas e latência dos simuladores, guião dos cenários e QR codes. */
export default function PaginaDemo() {
  const [sim, setSim] = useState(undefined); // undefined: a carregar; null: indisponível
  const [latencia, setLatencia] = useState({ minMs: '', maxMs: '' });
  const [aEditarLatencia, setAEditarLatencia] = useState(false);

  const carregar = useCallback(async () => {
    const r = await fetch('/sim/estado').then(x => x.json()).catch(() => null);
    if (!r) console.warn('[park&ride] simuladores indisponíveis em /sim/estado');
    setSim(r);
  }, []);

  useEffect(() => {
    carregar();
    const t = setInterval(carregar, 4000);
    return () => clearInterval(t);
  }, [carregar]);

  // mostra a latência do servidor, exceto enquanto o utilizador a está a alterar
  useEffect(() => { if (sim?.latencia && !aEditarLatencia) setLatencia(sim.latencia); }, [sim, aEditarLatencia]);

  async function alternarFalha(chave, ativa) {
    await fetch(`/sim/falhas/${chave}?ativa=${ativa}`, { method: 'POST' });
    console.info(`[park&ride] falha ${chave} ${ativa ? 'ligada' : 'desligada'}`);
    carregar();
  }

  async function aplicarLatencia(minMs, maxMs) {
    const r = await fetch(`/sim/latencia?minMs=${minMs}&maxMs=${maxMs}`, { method: 'POST' });
    if (!r.ok) { console.warn('[park&ride] latência recusada', await r.text()); return; }
    console.info(`[park&ride] latência dos simuladores: ${minMs}–${maxMs} ms`);
    setAEditarLatencia(false);
    carregar();
  }

  return (
    <>
      <Cabecalho titulo="Painel de demonstração" subtitulo="Pentágono Park&Ride · fora do sistema" inicio="/demo" />
      <main className="largo">
        <div className="grelha2">
          <div className="cartao">
            <h2>Falhas dos sistemas externos simulados</h2>
            <p className="nota">Liga e desliga falhas no MAP, na API Google Maps e no Sistema de Compra de Bilhetes.</p>
            {sim === null && <div className="caixa erro">Simuladores indisponíveis.</div>}
            {sim && Object.entries(sim.falhas).map(([k, v]) => (
              <label key={k} className="interruptor">
                <input type="checkbox" checked={v} onChange={e => alternarFalha(k, e.target.checked)} />
                <div><b>{k}</b><span>{sim.descricoes[k]}</span></div>
              </label>
            ))}

            <h3>Tempo de resposta simulado</h3>
            <p className="nota">Cada pedido ao MAP, à API Google Maps e à bilhética espera um tempo aleatório neste intervalo.</p>
            <form className="linha2" onSubmit={e => { e.preventDefault(); aplicarLatencia(latencia.minMs, latencia.maxMs); }}>
              <div>
                <label htmlFor="lat-min">Mínimo (ms)</label>
                <input id="lat-min" type="number" min="0" max="10000" step="100" value={latencia.minMs}
                       onChange={e => { setAEditarLatencia(true); setLatencia({ ...latencia, minMs: e.target.value }); }} />
              </div>
              <div>
                <label htmlFor="lat-max">Máximo (ms)</label>
                <input id="lat-max" type="number" min="0" max="10000" step="100" value={latencia.maxMs}
                       onChange={e => { setAEditarLatencia(true); setLatencia({ ...latencia, maxMs: e.target.value }); }} />
              </div>
              <div className="acoes" style={{ gridColumn: '1 / -1', marginTop: 4 }}>
                <button>Aplicar</button>
                <button type="button" className="sec" onClick={() => aplicarLatencia(0, 0)}>Sem atraso</button>
              </div>
            </form>

            <h3>Cobranças por chave de idempotência (RNF08)</h3>
            <div className="rolar">
              <table>
                <thead><tr><th>Idempotency-Key</th><th>Cobranças</th></tr></thead>
                <tbody>
                  {sim && Object.keys(sim.cobrancasPorChave).length === 0 && (
                    <tr><td colSpan="2" className="nota">Ainda não houve pagamentos.</td></tr>
                  )}
                  {sim && Object.entries(sim.cobrancasPorChave).map(([k, v]) => <tr key={k}><td>{k}</td><td>{v}</td></tr>)}
                </tbody>
              </table>
            </div>
          </div>

          <Guiao />
        </div>

        <div className="cartao">
          <h2>QR codes afixados nas paragens ({'{O4.2.d}'})</h2>
          <div className="titulos">
            {Object.entries(PARAGENS_COM_QR).map(([id, nome]) => <Qr key={id} valor={`PPR-QR:${id}`} titulo={nome} />)}
          </div>
        </div>
      </main>
    </>
  );
}

function Guiao() {
  return (
    <div className="cartao">
      <h2>Guião dos cenários</h2>
      <h3>C1 – criar pedido e receber proposta</h3>
      <ol className="nota">
        <li>Abra a <Link to="/" target="_blank">App</Link>, toque «Novo pedido», escolha «Largo da Oliveira, Guimarães» e «Pedir proposta».</li>
        <li>Recebe «pedido recebido» e, por push, a proposta (F1→F7). Aceite.</li>
      </ol>
      <h3>C2 – MAP indisponível</h3>
      <ol className="nota">
        <li>Ligue <code>mapIndisponivel</code> e espere ~70 s (a última leitura envelhece além dos 60 s).</li>
        <li>Faça um novo pedido: a proposta chega em ≤ 5 s marcada como <b>estimada</b>. Desligue para recuperar.</li>
      </ol>
      <h3>C3 – compra com emissão parcial anulada</h3>
      <ol className="nota">
        <li>Com um pedido aceite, ligue <code>emissaoParcial</code>.</li>
        <li>Na App: «Cheguei ao parque» → «estou no parque» → confirme a compra: a compra é anulada e reembolsada.</li>
        <li>Desligue e repita para ver os títulos emitidos. Teste também «estou a 2 km» (pede o QR code).</li>
      </ol>
      <h3>Outros</h3>
      <ul className="nota">
        <li><code>parquesProximosCheios</code>: o F7 propõe o parque das Taipas (raio alargado R).</li>
        <li><code>respostaPagamentoPerdida</code>: o conector repete o pagamento com a mesma chave e a tabela mostra 1 cobrança.</li>
        <li><Link to="/portal" target="_blank">Portal Municipal</Link>: crie um evento que bloqueie o parque de um pedido aceite (UC6.5).</li>
        <li><a href="http://localhost:8086" target="_blank" rel="noreferrer">Kafka UI</a>: veja as mensagens em cada tópico.</li>
      </ul>
    </div>
  );
}
