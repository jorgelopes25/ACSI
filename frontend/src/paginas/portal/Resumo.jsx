import { Link } from 'react-router-dom';
import Etiqueta from '../../componentes/Etiqueta.jsx';
import { dataHora } from '../../lib/formatos.js';

/** Página inicial do Portal: números gerais e os eventos que estão a decorrer ou vão começar. */
export default function Resumo({ zonas, eventos, parques }) {
  const agora = Date.now();
  const aDecorrer = eventos.filter(e => new Date(e.inicio) <= agora && new Date(e.fim) >= agora);
  const proximos = eventos.filter(e => new Date(e.inicio) > agora)
    .sort((a, b) => new Date(a.inicio) - new Date(b.inicio)).slice(0, 5);
  const municipios = new Set(zonas.map(z => z.municipio)).size;

  return (
    <>
      <div className="numeros">
        <Link to="/portal/zonas" className="numero"><b>{zonas.length}</b><span>zonas restritas</span><small>em {municipios} {municipios === 1 ? 'município' : 'municípios'}</small></Link>
        <Link to="/portal/eventos" className="numero"><b>{aDecorrer.length}</b><span>eventos a decorrer</span><small>{eventos.length} no total</small></Link>
        <div className="numero"><b>{parques.length}</b><span>parques</span><small>na rede Park&Ride</small></div>
      </div>

      <div className="cartao">
        <h2>Eventos a decorrer</h2>
        <ListaEventos lista={aDecorrer} vazio="Nenhum evento está a decorrer agora." />
        <h3>Próximos eventos</h3>
        <ListaEventos lista={proximos} vazio="Não há eventos agendados." />
        <div className="acoes"><Link className="botao sec" to="/portal/eventos">Gerir eventos</Link></div>
      </div>
    </>
  );
}

function ListaEventos({ lista, vazio }) {
  if (lista.length === 0) return <p className="nota">{vazio}</p>;
  return (
    <ul className="lista-simples">
      {lista.map(e => (
        <li key={e.idEvento}>
          <div><b>{e.nome}</b><small>{dataHora(e.inicio)} – {dataHora(e.fim)} · {(e.parquesAfetados || []).join(', ') || 'sem parques'}</small></div>
          <Etiqueta cor={e.efeito === 'bloquear' ? 'erro' : 'ok'}>{e.efeito === 'bloquear' ? 'Bloqueia' : 'Liberta'}</Etiqueta>
        </li>
      ))}
    </ul>
  );
}
