import { Link } from 'react-router-dom';
import Qr from '../../componentes/Qr.jsx';
import { dataHora } from '../../lib/formatos.js';
import { useApp } from './contexto.js';

/** Todos os títulos de transporte guardados neste dispositivo, agrupados por pedido. Funciona sem rede. */
export default function MeusTitulos() {
  const { estado } = useApp();
  const comTitulos = estado.ordem.map(id => estado.pedidos[id]).filter(p => p?.titulos?.length);

  if (comTitulos.length === 0) {
    return (
      <div className="cartao">
        <h2>Os meus títulos</h2>
        <p className="nota">Ainda não tem títulos de transporte. Depois de pagar uma viagem, os QR codes aparecem aqui e podem ser mostrados sem rede.</p>
        <div className="acoes"><Link className="botao" to="/novo">Fazer um pedido</Link></div>
      </div>
    );
  }

  return comTitulos.map(p => (
    <div key={p.idPedido} className="cartao">
      <div className="cabecalho-pedido">
        <h2>{p.destino}</h2>
        <Link to={`/pedido/${p.idPedido}`} className="nota">ver pedido</Link>
      </div>
      <p className="nota">{dataHora(p.criadoEm)} · {p.titulos.length} {p.titulos.length === 1 ? 'título' : 'títulos'}</p>
      <div className="titulos" style={{ marginTop: 12 }}>
        {p.titulos.map((t, i) => <Qr key={t.idTitulo} valor={t.qrCode} titulo={`Ocupante ${i + 1}`} codigo={t.idTitulo} />)}
      </div>
    </div>
  ));
}
