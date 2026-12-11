import { useEffect, useRef, useState } from 'react';
import { useAviso } from '../../componentes/Avisos.jsx';
import DesenhoZona from '../../mapa/DesenhoZona.jsx';
import { MUNICIPIOS } from '../../lib/dados.js';

// Retângulo em Azurém (Universidade do Minho), para a demonstração começar com algo no mapa.
const EXEMPLO = [[41.456, -8.293], [41.456, -8.284], [41.45, -8.284], [41.45, -8.293]];
const VAZIA = { idZona: '', nome: '', municipio: MUNICIPIOS[0], pontos: EXEMPLO };

/** UC5: lista das zonas e formulário de criar/editar, com o desenho da área no mapa. */
export default function Zonas({ zonas, executar, gravacoes }) {
  const aviso = useAviso();
  const [form, setForm] = useState(VAZIA);
  const [texto, setTexto] = useState(JSON.stringify(EXEMPLO)); // cantos escritos à mão
  const [enquadrar, setEnquadrar] = useState(0); // muda quando o mapa deve voltar a enquadrar
  const mapa = useRef(null);

  const definirPontos = pontos => { setForm(f => ({ ...f, pontos })); setTexto(pontos.length ? JSON.stringify(pontos) : ''); };

  function limpar() {
    setForm({ ...VAZIA, pontos: [] });
    setTexto('');
    setEnquadrar(n => n + 1);
  }
  // depois de uma gravação bem-sucedida, o formulário volta ao início
  // (o valor ao abrir a secção não conta: só as gravações feitas depois)
  const gravacoesAoAbrir = useRef(gravacoes);
  useEffect(() => { if (gravacoes !== gravacoesAoAbrir.current) limpar(); }, [gravacoes]);

  function editar(z) {
    setForm({ idZona: z.idZona, nome: z.nome, municipio: z.municipio, pontos: z.limites });
    setTexto(JSON.stringify(z.limites));
    setEnquadrar(n => n + 1);
    mapa.current?.scrollIntoView({ behavior: 'smooth', block: 'center' });
  }

  function escreverTexto(t) {
    setTexto(t);
    try { const p = JSON.parse(t); if (Array.isArray(p)) setForm(f => ({ ...f, pontos: p })); } catch { /* ainda a escrever */ }
  }

  function gravar(ev) {
    ev.preventDefault();
    if (form.pontos.length < 3) { aviso('A zona precisa de pelo menos 3 cantos. Toque no mapa para os acrescentar.'); return; }
    const d = { nome: form.nome, municipio: form.municipio, limites: form.pontos };
    if (form.idZona) executar('editarZona', { ...d, idZona: form.idZona }); else executar('criarZona', d);
  }

  const eliminar = z => { if (confirm(`Eliminar a zona «${z.nome}»?`)) executar('eliminarZona', { idZona: z.idZona }); };
  const outras = zonas.filter(z => z.idZona !== form.idZona); // a zona em edição sai da camada azul
  const todosOsCantos = form.pontos.length ? null : zonas.flatMap(z => z.limites || []);

  return (
    <div className="cartao">
      <h2>Zonas de acesso restrito</h2>
      <div className="rolar">
        <table className="empilhar">
          <thead><tr><th>Zona</th><th>Município</th><th>Vértices</th><th></th></tr></thead>
          <tbody>
            {zonas.length === 0 && <tr><td colSpan="4" className="nota">Não há zonas registadas.</td></tr>}
            {zonas.map(z => (
              <tr key={z.idZona}>
                <td><b>{z.nome}</b><br /><small>{z.idZona}</small></td>
                <td data-rotulo="Município">{z.municipio}</td>
                <td data-rotulo="Vértices">{z.limites?.length ?? 0}</td>
                <td><div className="acoes-linha">
                  <button className="sec" onClick={() => editar(z)}>Editar</button>
                  <button className="perigo" onClick={() => eliminar(z)}>Eliminar</button>
                </div></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <h3>{form.idZona ? `Editar zona «${form.nome}»` : 'Criar zona'}</h3>
      <form onSubmit={gravar}>
        <div className="linha2">
          <div>
            <label htmlFor="zona-nome">Nome</label>
            <input id="zona-nome" required value={form.nome} onChange={e => setForm({ ...form, nome: e.target.value })} />
          </div>
          <div>
            <label htmlFor="zona-municipio">Município</label>
            <select id="zona-municipio" value={form.municipio} onChange={e => setForm({ ...form, municipio: e.target.value })}>
              {MUNICIPIOS.map(m => <option key={m}>{m}</option>)}
            </select>
          </div>
        </div>

        <label>Área da zona</label>
        <div ref={mapa}>
          <DesenhoZona pontos={form.pontos} aoMudar={definirPontos} zonas={outras} aoEscolherZona={editar}
                       enquadrar={enquadrar} enquadrarEm={todosOsCantos} />
        </div>
        <div className="desenho-acoes">
          <button type="button" className="sec" onClick={() => definirPontos(form.pontos.slice(0, -1))}>Desfazer último ponto</button>
          <button type="button" className="sec" onClick={() => definirPontos([])}>Recomeçar desenho</button>
        </div>
        <p className="nota">Toque no mapa para acrescentar os cantos da zona, pela ordem do contorno. Arraste um canto
          para o mover. Toque numa zona já registada (a azul) para a editar.</p>
        <details className="avancado">
          <summary>Coordenadas dos cantos</summary>
          <label htmlFor="limites">Lista de pontos [lat, lon]</label>
          <textarea id="limites" value={texto} onChange={e => escreverTexto(e.target.value)} />
        </details>

        <div className="acoes">
          <button>Gravar zona</button>
          <button type="button" className="sec" onClick={limpar}>Limpar</button>
        </div>
      </form>
    </div>
  );
}
