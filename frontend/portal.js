import { Canal, $, $$, esc, dataHora, aviso, estadoLigacao } from './comum.js';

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
  $('#mensagem').innerHTML = '<div class="caixa info"><span class="girar"></span> A processar…</div>';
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
    <td>${esc(z.municipio)}</td><td>${z.limites?.length ?? 0}</td>
    <td><button class="sec" data-ez="${esc(z.idZona)}">Editar</button> <button class="perigo" data-xz="${esc(z.idZona)}">Eliminar</button></td></tr>`).join('')
    || '<tr><td colspan="4" class="nota">Não há zonas registadas.</td></tr>';
  $('#eventos').innerHTML = estado.eventos.map(e => `<tr><td><b>${esc(e.nome)}</b><br><small>${esc(e.idEvento)}</small></td>
    <td>${dataHora(e.inicio)}<br>${dataHora(e.fim)}</td><td>${esc((e.parquesAfetados || []).join(', '))}</td>
    <td><span class="etiqueta ${e.efeito === 'bloquear' ? 'erro' : ''}">${esc(e.efeito)}</span></td>
    <td><button class="sec" data-ee="${esc(e.idEvento)}">Editar</button> <button class="perigo" data-xe="${esc(e.idEvento)}">Eliminar</button></td></tr>`).join('')
    || '<tr><td colspan="5" class="nota">Não há eventos.</td></tr>';
  const marcados = new Set($$('#parques input:checked').map(i => i.value));
  $('#parques').innerHTML = (estado.parques || []).map(p => `<label class="chip" style="font-weight:500">
      <input type="checkbox" value="${esc(p.idParque)}" ${marcados.has(p.idParque) ? 'checked' : ''} style="width:auto;margin-right:4px">${esc(p.nome)}</label>`).join('')
    || '<span class="nota">A aguardar a tabela «ocupação» do MAP…</span>';

  $$('[data-xz]').forEach(b => b.onclick = () => confirm('Eliminar a zona?') && enviar('eliminarZona', { idZona: b.dataset.xz }));
  $$('[data-xe]').forEach(b => b.onclick = () => confirm('Eliminar o evento?') && enviar('eliminarEvento', { idEvento: b.dataset.xe }));
  $$('[data-ez]').forEach(b => b.onclick = () => {
    const z = estado.zonas.find(x => x.idZona === b.dataset.ez), f = $('#form-zona');
    f.idZona.value = z.idZona; f.nome.value = z.nome; f.municipio.value = z.municipio; f.limites.value = JSON.stringify(z.limites);
    $('#titulo-zona').textContent = 'Editar zona ' + z.idZona;
  });
  $$('[data-ee]').forEach(b => b.onclick = () => {
    const e = estado.eventos.find(x => x.idEvento === b.dataset.ee), f = $('#form-evento');
    f.idEvento.value = e.idEvento; f.nome.value = e.nome; f.efeito.value = e.efeito;
    f.inicio.value = local(e.inicio); f.fim.value = local(e.fim);
    $$('#parques input').forEach(i => { i.checked = (e.parquesAfetados || []).includes(i.value); });
    $('#titulo-evento').textContent = 'Editar evento ' + e.idEvento;
  });
}

const local = iso => { const d = new Date(iso); d.setMinutes(d.getMinutes() - d.getTimezoneOffset()); return d.toISOString().slice(0, 16); };

$('#form-zona').onsubmit = ev => {
  ev.preventDefault();
  const f = ev.target;
  let limites;
  try { limites = JSON.parse(f.limites.value); } catch { aviso('Polígono inválido (JSON).'); return; }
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
function limparZona() { const f = $('#form-zona'); f.idZona.value = ''; f.nome.value = ''; $('#titulo-zona').textContent = 'Criar zona'; }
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
