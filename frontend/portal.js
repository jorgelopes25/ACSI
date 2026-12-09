import { Canal, $, $$, esc, dataHora, aviso, estadoLigacao } from './comum.js';
import { mapaDisponivel, desenhoPoligono } from './mapa.js';

let token = sessionStorage.getItem('parkride.token') || '';
let estado = { zonas: [], eventos: [], parques: [] };
let ultimoComando = null;

const canal = new Canal(receber, estadoLigacao);
canal.quandoLigar(() => { if (token) canal.enviar('entrarMunicipal', null, { token }); });

$('#form-entrar').onsubmit = ev => {
  ev.preventDefault();
  token = ev.target.token.value;
  canal.enviar('entrarMunicipal', null, { token });
};

function enviar(acao, dados) {
  ultimoComando = { acao, dados };
  canal.enviar(acao, null, dados);
  $('#mensagem').innerHTML = '<div class="caixa info"><span class="girar"></span>&ensp;A gravar…</div>';
}

function receber(m) {
  const d = m.dados || {};
  if (m.tipo === 'entradaMunicipal') {
    if (!d.ok) { aviso('Token inválido.'); sessionStorage.removeItem('parkride.token'); return; }
    sessionStorage.setItem('parkride.token', token);
    $('#entrar').classList.add('escondido');
    $('#painel').classList.remove('escondido');
    canal.enviar('listarMunicipal', null, {});
  } else if (m.tipo === 'estadoMunicipal') {
    estado = d;
    desenhar();
    desenho?.zonas(estado.zonas.filter(z => z.idZona !== $('#form-zona').idZona.value), editarZona);
  } else if (m.tipo === 'operacaoMunicipal') {
    if (!d.ok && d.pedeConfirmacao && ultimoComando && confirm(d.mensagem)) {
      enviar(ultimoComando.acao, { ...ultimoComando.dados, confirmar: true });
      return;
    }
    $('#mensagem').innerHTML = `<div class="caixa ${d.ok ? 'ok' : 'erro'}">${esc(d.mensagem)}</div>`;
    if (d.ok) { limparZona(); limparEvento(); }
  }
}

function desenhar() {
  $('#zonas').innerHTML = estado.zonas.map(z => `<tr><td><b>${esc(z.nome)}</b><br><small>${esc(z.idZona)}</small></td>
    <td data-rotulo="Município">${esc(z.municipio)}</td><td data-rotulo="Vértices">${z.limites?.length ?? 0}</td>
    <td><div class="acoes-linha"><button class="sec" data-ez="${esc(z.idZona)}">Editar</button><button class="perigo" data-xz="${esc(z.idZona)}">Eliminar</button></div></td></tr>`).join('')
    || '<tr><td colspan="4" class="nota">Não há zonas registadas.</td></tr>';
  $('#eventos').innerHTML = estado.eventos.map(e => `<tr><td><b>${esc(e.nome)}</b><br><small>${esc(e.idEvento)}</small></td>
    <td data-rotulo="Período">${dataHora(e.inicio)}<br>${dataHora(e.fim)}</td><td data-rotulo="Parques">${esc((e.parquesAfetados || []).join(', '))}</td>
    <td data-rotulo="Efeito"><span class="etiqueta ${e.efeito === 'bloquear' ? 'erro' : 'ok'}">${e.efeito === 'bloquear' ? 'Bloqueia' : 'Liberta'}</span></td>
    <td><div class="acoes-linha"><button class="sec" data-ee="${esc(e.idEvento)}">Editar</button><button class="perigo" data-xe="${esc(e.idEvento)}">Eliminar</button></div></td></tr>`).join('')
    || '<tr><td colspan="5" class="nota">Não há eventos.</td></tr>';
  const marcados = new Set($$('#parques input:checked').map(i => i.value));
  $('#parques').innerHTML = (estado.parques || []).map(p => `<label class="chip">
      <input type="checkbox" value="${esc(p.idParque)}" ${marcados.has(p.idParque) ? 'checked' : ''}>${esc(p.nome)}</label>`).join('')
    || '<span class="nota">A carregar a lista de parques…</span>';

  $$('[data-xz]').forEach(b => b.onclick = () => confirm('Eliminar a zona?') && enviar('eliminarZona', { idZona: b.dataset.xz }));
  $$('[data-xe]').forEach(b => b.onclick = () => confirm('Eliminar o evento?') && enviar('eliminarEvento', { idEvento: b.dataset.xe }));
  $$('[data-ez]').forEach(b => b.onclick = () => editarZona(estado.zonas.find(x => x.idZona === b.dataset.ez)));
  $$('[data-ee]').forEach(b => b.onclick = () => {
    const e = estado.eventos.find(x => x.idEvento === b.dataset.ee), f = $('#form-evento');
    f.idEvento.value = e.idEvento; f.nome.value = e.nome; f.efeito.value = e.efeito;
    f.inicio.value = local(e.inicio); f.fim.value = local(e.fim);
    $$('#parques input').forEach(i => { i.checked = (e.parquesAfetados || []).includes(i.value); });
    $('#titulo-evento').textContent = 'Editar evento ' + e.idEvento;
  });
}

function editarZona(z) {
  const f = $('#form-zona');
  f.idZona.value = z.idZona; f.nome.value = z.nome; f.municipio.value = z.municipio; f.limites.value = JSON.stringify(z.limites);
  $('#titulo-zona').textContent = 'Editar zona «' + z.nome + '»';
  if (desenho) {
    desenho.zonas(estado.zonas.filter(o => o.idZona !== z.idZona), editarZona); // a zona em edição sai da camada azul
    desenho.definir(z.limites);
  }
  f.nome.focus({ preventScroll: true });
  $('#mapa-zona').scrollIntoView({ behavior: 'smooth', block: 'center' });
}

// ── Desenho da zona no mapa, sincronizado com a lista de coordenadas ──
let desenho = null;
if (mapaDisponivel()) {
  const campo = $('#form-zona').limites;
  desenho = desenhoPoligono($('#mapa-zona'), pontos => { campo.value = pontos.length ? JSON.stringify(pontos) : ''; });
  campo.addEventListener('input', () => {
    try { desenho.definir(JSON.parse(campo.value), false); } catch { /* ainda a escrever */ }
  });
  $('#desfazer-ponto').onclick = () => desenho.desfazer();
  $('#recomecar-desenho').onclick = () => desenho.limpar();
  // o painel só fica visível depois de entrar: só então se mostra o exemplo inicial
  new MutationObserver(() => {
    if (!$('#painel').classList.contains('escondido')) { desenho.mapa.invalidateSize(); desenho.definir(JSON.parse(campo.value || '[]')); }
  }).observe($('#painel'), { attributes: true, attributeFilter: ['class'] });
} else {
  ['#mapa-zona', '#desenho-acoes', '#ajuda-desenho'].forEach(s => $(s).classList.add('escondido'));
  $('#detalhe-limites').open = true;
}

const local = iso => { const d = new Date(iso); d.setMinutes(d.getMinutes() - d.getTimezoneOffset()); return d.toISOString().slice(0, 16); };

$('#form-zona').onsubmit = ev => {
  ev.preventDefault();
  const f = ev.target;
  let limites;
  try { limites = JSON.parse(f.limites.value); } catch { aviso('Desenhe a zona no mapa: faltam os cantos.'); return; }
  if (!Array.isArray(limites) || limites.length < 3) { aviso('A zona precisa de pelo menos 3 cantos.'); return; }
  const dados = { nome: f.nome.value, municipio: f.municipio.value, limites };
  if (f.idZona.value) enviar('editarZona', { ...dados, idZona: f.idZona.value }); else enviar('criarZona', dados);
};
$('#form-evento').onsubmit = ev => {
  ev.preventDefault();
  const f = ev.target;
  const dados = { nome: f.nome.value, inicio: new Date(f.inicio.value).toISOString(), fim: new Date(f.fim.value).toISOString(),
    efeito: f.efeito.value, parquesAfetados: $$('#parques input:checked').map(i => i.value) };
  if (f.idEvento.value) enviar('editarEvento', { ...dados, idEvento: f.idEvento.value }); else enviar('criarEvento', dados);
};
function limparZona() {
  const f = $('#form-zona'); f.idZona.value = ''; f.nome.value = ''; f.limites.value = '';
  $('#titulo-zona').textContent = 'Criar zona';
  if (desenho) {
    desenho.limpar();
    desenho.zonas(estado.zonas, editarZona);
    const todos = estado.zonas.flatMap(z => z.limites || []);
    if (todos.length) desenho.mapa.fitBounds(todos, { padding: [30, 30], maxZoom: 15 });
  }
}
function limparEvento() {
  const f = $('#form-evento'); f.idEvento.value = ''; f.nome.value = '';
  $$('#parques input').forEach(i => { i.checked = false; }); $('#titulo-evento').textContent = 'Criar evento';
}
$('#limpar-zona').onclick = limparZona;
$('#limpar-evento').onclick = limparEvento;
(() => {
  const agora = new Date(); agora.setMinutes(0, 0, 0);
  $('#form-evento').inicio.value = local(agora.toISOString());
  $('#form-evento').fim.value = local(new Date(agora.getTime() + 6 * 3600e3).toISOString());
})();
