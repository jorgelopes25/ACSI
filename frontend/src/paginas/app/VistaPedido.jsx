import { useEffect } from 'react';
import { Navigate, useNavigate, useParams } from 'react-router-dom';
import Etiqueta from '../../componentes/Etiqueta.jsx';
import Girar from '../../componentes/Girar.jsx';
import { ocupantesTxt } from '../../lib/formatos.js';
import { useApp } from './contexto.js';
import Proposta from './Proposta.jsx';
import PedidoAceite from './PedidoAceite.jsx';
import Compra from './Compra.jsx';
import Titulos from './Titulos.jsx';

/** Ecrã de um pedido: mostra os blocos que fazem sentido para o estado em que ele está. */
export default function VistaPedido() {
  const { id } = useParams();
  const { estado, enviar } = useApp();
  const p = estado.pedidos[id];

  // ao abrir, pede o estado ao servidor (pode ter mudado com a App fechada)
  useEffect(() => { if (p) enviar('consultar', id); }, [id]); // eslint-disable-line react-hooks/exhaustive-deps

  if (!p) return <Navigate to="/" replace />;

  const aCalcular = p.estado === 'Submetido' && !p.proposta && !p.erro;
  return (
    <>
      <div className="cartao">
        <div className="cabecalho-pedido">
          <div>
            <h2>{p.destino}</h2>
            <p className="nota">{ocupantesTxt(p.ocupantes)} · pedido {p.idPedido}</p>
          </div>
          <Etiqueta>{p.estado}</Etiqueta>
        </div>
        {p.aviso && <div className="caixa aviso">{p.aviso}</div>}
      </div>

      {aCalcular && (
        <div className="cartao a-calcular">
          <Girar />
          <div>
            <b>Pedido recebido.</b> Estamos a procurar o melhor parque.
            <p className="nota">A proposta aparece aqui assim que estiver pronta.</p>
          </div>
        </div>
      )}

      {p.erro && p.estado === 'Sem proposta' && <ErroPedido p={p} />}
      {p.proposta && ['Submetido', 'Proposta apresentada'].includes(p.estado) && <Proposta key={p.proposta.idProposta} p={p} proposta={p.proposta} />}
      {p.novaProposta && p.estado === 'Aceite' && <Proposta key={p.novaProposta.idProposta} p={p} proposta={p.novaProposta} nova />}
      {p.estado === 'Aceite' && p.aceite && <PedidoAceite p={p} />}
      {p.compra?.fase && <Compra p={p} />}
      {p.titulos?.length > 0 && <Titulos titulos={p.titulos} />}
    </>
  );
}

/** Pedido sem proposta: mensagem do servidor e o que o utilizador pode fazer a seguir. */
function ErroPedido({ p }) {
  const { submeter } = useApp();
  const navegar = useNavigate();
  const e = p.erro;
  return (
    <div className="cartao">
      <div className="caixa erro">{e.mensagem}</div>
      {e.codigoErro === 'FORA_ZONA_RESTRITA' ? (
        <div className="acoes">
          <button onClick={() => submeter(p, true)}>Prosseguir mesmo assim</button>
          <button className="sec" onClick={() => navegar('/novo')}>Outro destino</button>
        </div>
      ) : e.sugestoes?.length ? (
        <>
          <p className="nota">Sugestões:</p>
          <div className="chips">
            {e.sugestoes.map(s => (
              <button key={s} className="chip" onClick={() => submeter({ ...p, destino: s, destinoCoordenadas: null })}>{s}</button>
            ))}
          </div>
        </>
      ) : (
        <div className="acoes"><button className="sec" onClick={() => submeter(p)}>Tentar de novo</button></div>
      )}
    </div>
  );
}
