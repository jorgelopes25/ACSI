import { useState } from 'react';
import SeletorPonto from '../../mapa/SeletorPonto.jsx';
import { rotuloPonto } from '../../lib/formatos.js';
import { useApp } from './contexto.js';
import { emCompra } from './estadoPedidos.js';
import Opcao from './Opcao.jsx';

/** Pedido aceite: parque escolhido, navegação, início da compra, edição (UC1.2) e eliminação (UC1.3). */
export default function PedidoAceite({ p }) {
  const { enviar, dispatch } = useApp();
  const [aEditar, setAEditar] = useState(false);
  const o = p.aceite.parque || {};
  const destinoMapa = o.posicaoParque ? `${o.posicaoParque.lat},${o.posicaoParque.lon}` : encodeURIComponent(o.nomeParque || '');
  const bloqueado = emCompra(p);

  const comprar = () => {
    dispatch({ tipo: 'alterar', idPedido: p.idPedido, dados: { compra: { fase: 'presenca' } } });
    enviar('comprarTitulos', p.idPedido);
  };
  const eliminar = () => { if (confirm('Eliminar este pedido?')) enviar('eliminar', p.idPedido); };

  return (
    <div className="cartao">
      <h2>Pedido aceite</h2>
      <Opcao o={o} />
      <div className="acoes">
        <a className="botao sec" target="_blank" rel="noopener noreferrer"
           href={`https://www.google.com/maps/dir/?api=1&destination=${destinoMapa}`}>Navegar até ao parque</a>
        {!bloqueado && <button onClick={comprar}>Cheguei ao parque: comprar títulos</button>}
      </div>
      {!bloqueado && (
        <div className="acoes">
          <button className="sec" onClick={() => setAEditar(!aEditar)}>Editar</button>
          <button className="perigo" onClick={eliminar}>Eliminar</button>
        </div>
      )}
      {aEditar && <EditarPedido p={p} aoFechar={() => setAEditar(false)} />}
    </div>
  );
}

/** UC1.2 Editar Pedido: novo destino (escrito ou no mapa) e/ou número de ocupantes; o servidor recalcula a proposta. */
function EditarPedido({ p, aoFechar }) {
  const { enviar, dispatch, zonas } = useApp();
  const [destino, setDestino] = useState(p.destino);
  const [ocupantes, setOcupantes] = useState(p.ocupantes);
  const [ponto, setPonto] = useState(null);
  const [mapaAberto, setMapaAberto] = useState(false);

  const marcar = q => { setPonto(q); if (q) setDestino(rotuloPonto(q)); };

  function gravar(ev) {
    ev.preventDefault();
    const d = destino.trim();
    const coords = ponto && d === rotuloPonto(ponto) ? ponto : null;
    dispatch({ tipo: 'alterar', idPedido: p.idPedido, dados: { edicao: { destino: d, ocupantes, destinoCoordenadas: coords } } });
    enviar('editar', p.idPedido, { destino: d, ocupantes, ...(coords ? { destinoCoordenadas: coords } : {}) });
    aoFechar();
  }

  return (
    <form onSubmit={gravar} style={{ marginTop: 10 }}>
      <label htmlFor="novo-destino">Novo destino</label>
      <input id="novo-destino" value={destino} onChange={e => setDestino(e.target.value)} />
      <div className="mapa-barra">
        <button type="button" className="sec" onClick={() => setMapaAberto(!mapaAberto)}>
          {mapaAberto ? 'Esconder o mapa' : 'Marcar no mapa'}
        </button>
      </div>
      {mapaAberto && <SeletorPonto valor={ponto || p.destinoCoordenadas} aoMudar={marcar} zonas={zonas}
                                   rotulo="Mapa para marcar o novo destino" />}
      <label htmlFor="novos-ocupantes">Ocupantes</label>
      <input id="novos-ocupantes" type="number" min="1" max="9" value={ocupantes}
             onChange={e => setOcupantes(Number(e.target.value))} />
      <div className="acoes">
        <button type="submit">Recalcular proposta</button>
        <button type="button" className="sec" onClick={aoFechar}>Fechar</button>
      </div>
    </form>
  );
}
