import { useEffect, useRef, useState } from 'react';
import Etiqueta from '../../componentes/Etiqueta.jsx';
import { dataHora, paraDataLocal } from '../../lib/formatos.js';

function vazio() {
  const agora = new Date();
  agora.setMinutes(0, 0, 0);
  return {
    idEvento: '', nome: '', efeito: 'bloquear', parques: [],
    inicio: paraDataLocal(agora.toISOString()),
    fim: paraDataLocal(new Date(agora.getTime() + 6 * 3600e3).toISOString()),
  };
}

/** UC6: eventos que bloqueiam ou libertam parques num período. */
export default function Eventos({ eventos, parques, executar, gravacoes }) {
  const [form, setForm] = useState(vazio);
  const mudar = campo => e => setForm({ ...form, [campo]: e.target.value });
  const gravacoesAoAbrir = useRef(gravacoes);
  useEffect(() => { if (gravacoes !== gravacoesAoAbrir.current) setForm(vazio()); }, [gravacoes]);

  const alternarParque = id => setForm(f => ({
    ...f, parques: f.parques.includes(id) ? f.parques.filter(x => x !== id) : [...f.parques, id],
  }));

  function editar(e) {
    setForm({ idEvento: e.idEvento, nome: e.nome, efeito: e.efeito, parques: e.parquesAfetados || [],
      inicio: paraDataLocal(e.inicio), fim: paraDataLocal(e.fim) });
  }

  function gravar(ev) {
    ev.preventDefault();
    const d = { nome: form.nome, inicio: new Date(form.inicio).toISOString(), fim: new Date(form.fim).toISOString(),
      efeito: form.efeito, parquesAfetados: form.parques };
    if (form.idEvento) executar('editarEvento', { ...d, idEvento: form.idEvento }); else executar('criarEvento', d);
  }

  const eliminar = e => { if (confirm(`Eliminar o evento «${e.nome}»?`)) executar('eliminarEvento', { idEvento: e.idEvento }); };

  return (
    <div className="cartao">
      <h2>Eventos</h2>
      <div className="rolar">
        <table className="empilhar">
          <thead><tr><th>Evento</th><th>Período</th><th>Parques</th><th>Efeito</th><th></th></tr></thead>
          <tbody>
            {eventos.length === 0 && <tr><td colSpan="5" className="nota">Não há eventos.</td></tr>}
            {eventos.map(e => (
              <tr key={e.idEvento}>
                <td><b>{e.nome}</b><br /><small>{e.idEvento}</small></td>
                <td data-rotulo="Período">{dataHora(e.inicio)}<br />{dataHora(e.fim)}</td>
                <td data-rotulo="Parques">{(e.parquesAfetados || []).join(', ')}</td>
                <td data-rotulo="Efeito">
                  <Etiqueta cor={e.efeito === 'bloquear' ? 'erro' : 'ok'}>{e.efeito === 'bloquear' ? 'Bloqueia' : 'Liberta'}</Etiqueta>
                </td>
                <td><div className="acoes-linha">
                  <button className="sec" onClick={() => editar(e)}>Editar</button>
                  <button className="perigo" onClick={() => eliminar(e)}>Eliminar</button>
                </div></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <h3>{form.idEvento ? `Editar evento ${form.idEvento}` : 'Criar evento'}</h3>
      <form onSubmit={gravar}>
        <label htmlFor="evento-nome">Nome</label>
        <input id="evento-nome" required placeholder="ex.: Feira de São Mateus" value={form.nome} onChange={mudar('nome')} />
        <div className="linha2">
          <div><label htmlFor="evento-inicio">Início</label><input id="evento-inicio" type="datetime-local" required value={form.inicio} onChange={mudar('inicio')} /></div>
          <div><label htmlFor="evento-fim">Fim</label><input id="evento-fim" type="datetime-local" required value={form.fim} onChange={mudar('fim')} /></div>
        </div>
        <label>Parques afetados</label>
        <div className="chips">
          {parques.length === 0 && <span className="nota">A carregar a lista de parques…</span>}
          {parques.map(p => (
            <label key={p.idParque} className="chip">
              <input type="checkbox" checked={form.parques.includes(p.idParque)} onChange={() => alternarParque(p.idParque)} />
              {p.nome}
            </label>
          ))}
        </div>
        <label htmlFor="evento-efeito">Efeito</label>
        <select id="evento-efeito" value={form.efeito} onChange={mudar('efeito')}>
          <option value="bloquear">Bloquear</option>
          <option value="libertar">Libertar</option>
        </select>
        <div className="acoes">
          <button>Gravar evento</button>
          <button type="button" className="sec" onClick={() => setForm(vazio())}>Limpar</button>
        </div>
      </form>
      <p className="nota">Se o evento bloquear um parque com pedidos já aceites, os condutores são avisados e recebem uma alternativa.</p>
    </div>
  );
}
