import { useState } from 'react';
import Girar from '../../componentes/Girar.jsx';
import { euros } from '../../lib/formatos.js';
import { MEIOS_PAGAMENTO } from '../../lib/dados.js';
import { useApp } from './contexto.js';
import LeitorQR from './LeitorQR.jsx';

const PASSOS = ['Confirmar presença no parque', 'Obter código promocional', 'Preço e confirmação', 'Pagamento', 'Títulos emitidos'];
/** Em que passo da lista está cada fase da compra. */
const PASSO_DA_FASE = { presenca: 0, qr: 0, codigo: 1, resumo: 2, pagamento: 3, concluida: 4 };

/** Compra de títulos (saga do C3), passo a passo. */
export default function Compra({ p }) {
  const c = p.compra;
  const atual = PASSO_DA_FASE[c.fase] ?? -1;
  return (
    <div className="cartao">
      <h2>Compra de títulos</h2>
      <ol className="passos">
        {PASSOS.map((t, k) => (
          <li key={t} className={k < atual || c.fase === 'concluida' ? 'feito' : k === atual ? 'atual' : ''}>{t}</li>
        ))}
      </ol>
      <CorpoDaFase p={p} />
    </div>
  );
}

function CorpoDaFase({ p }) {
  const { enviar, dispatch } = useApp();
  const c = p.compra;
  const desistir = () => enviar('cancelarCompra', p.idPedido);
  const tentarDeNovo = () => {
    dispatch({ tipo: 'alterar', idPedido: p.idPedido, dados: { compra: { fase: 'presenca' } } });
    enviar('comprarTitulos', p.idPedido);
  };

  switch (c.fase) {
    case 'presenca':
      return <p><Girar />&ensp;A confirmar a presença…</p>;
    case 'qr':
      return <LerQrDaParagem p={p} aoDesistir={desistir} />;
    case 'codigo':
      return (
        <>
          <div className="caixa ok">
            Presença confirmada ({c.presenca?.metodo}{c.presenca?.distanciaM != null ? `, a ${c.presenca.distanciaM} m` : ''}).
          </div>
          <p><Girar />&ensp;A obter o código promocional e o preço…</p>
        </>
      );
    case 'resumo':
      return <Resumo p={p} aoDesistir={desistir} />;
    case 'pagamento':
      return <p><Girar />&ensp;<b>A processar a compra…</b> Os títulos aparecem aqui em poucos segundos.</p>;
    case 'concluida':
      return <div className="caixa ok">Compra concluída. Boa viagem!</div>;
    case 'anulada': case 'falhou': case 'semPresenca':
      return (
        <>
          <div className="caixa erro">{c.mensagem}</div>
          <div className="acoes"><button className="sec" onClick={tentarDeNovo}>Tentar de novo</button></div>
        </>
      );
    default:
      return null;
  }
}

/** UC4.2: confirmar a presença lendo o QR code afixado na paragem do parque. */
function LerQrDaParagem({ p, aoDesistir }) {
  const { enviar } = useApp();
  const [codigo, setCodigo] = useState('');
  const validar = valor => enviar('lerQR', p.idPedido, { codigo: valor.trim() });
  return (
    <>
      {p.compra.motivo && <div className="caixa aviso">{p.compra.motivo}</div>}
      <p>Leia o QR code afixado na paragem do parque.</p>
      <LeitorQR aoLer={validar} />
      <form className="acoes" onSubmit={e => { e.preventDefault(); validar(codigo); }}>
        <input value={codigo} onChange={e => setCodigo(e.target.value)} placeholder="ou introduza o código, ex.: PPR-QR:PG-PNT-01" />
        <button type="submit">Validar</button>
      </form>
      <p className="nota">Demonstração:</p>
      <div className="chips">
        <button className="chip" onClick={() => validar(`PPR-QR:${p.aceite?.parque?.paragemEmbarque}`)}>QR da paragem do parque</button>
        <button className="chip" onClick={() => validar('PPR-QR:PG-TOU-01')}>QR de outra paragem</button>
        <button className="chip" onClick={aoDesistir}>Desistir</button>
      </div>
    </>
  );
}

/** Preço, código promocional e escolha do meio de pagamento. */
function Resumo({ p, aoDesistir }) {
  const { enviar, dispatch } = useApp();
  const [meio, setMeio] = useState(MEIOS_PAGAMENTO[0].valor);
  const c = p.compra;
  const r = c.resumo || {};
  const pagar = () => {
    dispatch({ tipo: 'alterar', idPedido: p.idPedido, dados: { compra: { ...c, fase: 'pagamento', mensagem: null } } });
    enviar('confirmarPagamento', p.idPedido, { meioPagamento: meio });
  };
  return (
    <>
      {c.mensagem && <div className="caixa erro">{c.mensagem}</div>}
      <dl className="detalhe">
        <dt>Títulos</dt><dd>{r.nTitulos} × {euros(r.precoUnitario)} (um por ocupante)</dd>
        <dt>Carreira</dt><dd>{r.carreira}</dd>
        <dt>Código</dt><dd>{r.codigo ? `${r.codigo} (−${r.descontoPercent}%)` : 'sem desconto'}</dd>
        <dt>Desconto</dt><dd>{euros(r.desconto)}</dd>
        <dt>Total</dt><dd><b>{euros(r.precoTotal)}</b></dd>
      </dl>
      <label htmlFor="meio">Meio de pagamento</label>
      <select id="meio" value={meio} onChange={e => setMeio(e.target.value)}>
        {MEIOS_PAGAMENTO.map(m => <option key={m.valor} value={m.valor}>{m.nome}</option>)}
      </select>
      <div className="acoes">
        <button onClick={pagar}>Confirmar compra</button>
        <button className="sec" onClick={aoDesistir}>Desistir</button>
      </div>
    </>
  );
}
