import { Link, useMatch, useNavigate } from 'react-router-dom';
import Etiqueta from '../../componentes/Etiqueta.jsx';
import { IconeBilhete, IconeMais } from '../../componentes/Icones.jsx';
import { hora, ocupantesTxt } from '../../lib/formatos.js';
import { useApp } from './contexto.js';

/** Botão "Novo pedido" e lista dos pedidos feitos neste dispositivo. */
export default function ListaPedidos() {
  const { estado } = useApp();
  const navegar = useNavigate();
  const aberto = useMatch('/pedido/:id')?.params.id;

  return (
    <>
      <button className="bloco" onClick={() => navegar('/novo')}><IconeMais /> Novo pedido</button>
      <div className="cartao lista-pedidos">
        <h2>Os meus pedidos</h2>
        {estado.ordem.length === 0 && <p className="nota">Ainda não fez pedidos.</p>}
        {estado.ordem.map(id => {
          const p = estado.pedidos[id];
          if (!p) return null;
          return (
            <Link key={id} to={`/pedido/${id}`} className={`item ${aberto === id ? 'ativo' : ''}`}>
              <div>
                <b>{p.destino}</b>
                <small>{hora(p.criadoEm)} · {ocupantesTxt(p.ocupantes)}</small>
              </div>
              <Etiqueta>{p.estado}</Etiqueta>
            </Link>
          );
        })}
      </div>
      {estado.ordem.some(id => estado.pedidos[id]?.titulos?.length) && (
        <Link className="botao sec bloco so-largo" to="/titulos"><IconeBilhete /> Os meus títulos</Link>
      )}
      <p className="nota">Com o veículo em movimento, a aplicação deve ser usada por um passageiro.</p>
    </>
  );
}
