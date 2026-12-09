import { Canal, $, $$, esc, hora, euros, aviso, estadoLigacao, qrSvg } from './comum.js';
import { mapaDisponivel, seletorPonto } from './mapa.js';

// ───────────── Estado local (localStorage) ─────────────
const GUARDAR = 'parkride.app.v1';
const DESTINOS = [
  'Largo da Oliveira, Guimarães', 'Castelo de Guimarães', 'Paço dos Duques, Guimarães',
  'Sé de Braga', 'Universidade do Minho Azurém, Guimarães', 'Rua de Santo António',
];
const PARAGENS = {
  'PG-TAI-01': 'Caldas das Taipas', 'PG-PNT-01': 'Ponte (Parque)', 'PG-SLV-02': 'Silvares (Parque)',
  'PG-PEV-01': 'Pevidém (Parque)', 'PG-AZU-01': 'Azurém (Parque)', 'PG-MUR-01': 'Mumadona',
  'PG-TOU-01': 'Toural', 'PG-BRG-EST': 'Estádio Municipal (Parque)', 'PG-BRG-AV': 'Avenida Central',
};
const nomeParagem = id => PARAGENS[id] || id;

const est = carregar();
let pendente = null;      // dados do formulário à espera do idPedido (pedidoSubmetido)
let editar = false;       // formulário de edição aberto (UC1.2)
let pontoEdicao = null;   // novo destino marcado no mapa durante a edição

function carregar() {
  const e = JSON.parse(localStorage.getItem(GUARDAR) || 'null') || { pedidos: {}, ordem: [] };
  e.idRequerente ||= 'REQ-' + Math.random().toString(36).slice(2, 8).toUpperCase();
  e.vista = 'inicio';
  for (const p of Object.values(e.pedidos)) delete p.mensagens; // versões antigas guardavam o registo no ecrã
  return e;
}
function guardar() {
  localStorage.setItem(GUARDAR, JSON.stringify({ ...est, vista: undefined }));
}
const atual = () => est.pedidos[est.atual];

// ───────────── Canal ─────────────
const canal = new Canal(receber, estadoLigacao);
canal.quandoLigar(() => { canal.enviar('subscrever', null, { idsPedido: est.ordem }); canal.enviar('listarZonas', null); });
let zonas = [];

function receber(m) {
  if (m.tipo === 'zonas') { zonas = m.dados?.zonas || []; seletores.forEach(sp => sp.zonas(zonas)); return; }
  if (m.tipo === 'pedidoSubmetido' && pendente) {
    const p = { idPedido: m.idPedido, ...pendente, estado: 'Submetido', criadoEm: new Date().toISOString(), compra: {} };
    est.pedidos[m.idPedido] = p;
    est.ordem.unshift(m.idPedido);
    pendente = null;
    abrir(m.idPedido);
  }
  const p = est.pedidos[m.idPedido];
  if (!p) return;
  const d = m.dados || {};
  p.compra ||= {};
  switch (m.tipo) {
    case 'pedidoRecebido': p.estado = 'Submetido'; break;
    case 'proposta':
      if (p.estado === 'Aceite') p.novaProposta = d; else { p.proposta = d; p.estado = 'Proposta apresentada'; p.erro = null; }
      break;
    case 'erro':
      if (p.estado === 'Aceite') p.aviso = d.mensagem; else { p.erro = d; p.estado = 'Sem proposta'; }
      break;
    case 'pedidoAceite':
      p.estado = 'Aceite'; p.aceite = d;
      if (p.novaProposta && p.novaProposta.idProposta === d.idProposta) { p.proposta = p.novaProposta; p.novaProposta = null; }
      if (p.edicao) { Object.assign(p, p.edicao); p.edicao = null; }
      p.aviso = null;
      break;
    case 'propostaExpirada': aviso(d.mensagem); p.proposta = null; if (p.estado !== 'Aceite') p.estado = 'Submetido'; break;
    case 'edicaoRecebida': aviso('Edição recebida. A calcular uma nova proposta…'); break;
    case 'pedidoCancelado': p.estado = 'Cancelado'; break;
    case 'pedidoAfetadoPorEvento': p.aviso = d.mensagem; break;
    case 'estadoPedido':
      p.estado = d.estado;
      if (d.proposta) p.proposta = d.proposta;
      if (d.estado === 'Aceite' && d.proposta && !p.aceite)
        p.aceite = { idProposta: d.id_proposta, opcao: d.opcao, parque: opcaoDe(d.proposta, d.opcao) };
      break;
    case 'aceitacaoRecusada': case 'edicaoRecusada': case 'eliminacaoRecusada': case 'compraRecusada':
      aviso(d.motivo); if (m.tipo === 'compraRecusada') p.compra = {}; break;
    case 'pedirLocalizacao': pedirLocalizacao(p); break;
    case 'pedirLeituraQR': p.compra.fase = 'qr'; p.compra.motivo = d.motivo; break;
    case 'presencaConfirmada': p.compra.fase = 'codigo'; p.compra.presenca = d; fecharModal(); break;
    case 'presencaNaoConfirmada': p.compra.fase = 'semPresenca'; p.compra.mensagem = d.motivo; break;
    case 'avisoCompra': aviso(d.mensagem); (p.compra.notas ||= []).push(d.mensagem); break;
    case 'resumoCompra': p.compra.fase = 'resumo'; p.compra.resumo = d; break;
    case 'pagamentoRecusado': p.compra.fase = 'resumo'; p.compra.mensagem = 'Pagamento recusado: ' + d.motivo; break;
    case 'titulosEmitidos': p.compra.fase = 'concluida'; p.titulos = d.titulos; p.estado = 'Concluído'; break;
    case 'compraAnulada': p.compra.fase = 'anulada'; p.compra.mensagem = d.mensagem; p.estado = 'Compra anulada'; break;
    case 'compraFalhou': p.compra.fase = 'falhou'; p.compra.mensagem = d.motivo; break;
    case 'compraCancelada': p.compra = {}; break;
  }
  guardar();
  if (est.vista === 'pedido' && est.atual === m.idPedido) desenharPedido();
  desenharInicio();
}

const opcaoDe = (prop, i) => (!i ? prop.proposta : (prop.alternativas || [])[i - 1]);

// ───────────── Navegação ─────────────
// Telemóvel: um ecrã de cada vez. Ecrã largo: lista de pedidos sempre visível à esquerda.
const ecraLargo = matchMedia('(min-width: 960px)');
function mostrar(vista) {
  const largo = ecraLargo.matches;
  if (largo && vista === 'inicio') { prepararFormulario(); vista = 'novo'; }
  est.vista = vista;
  $('#vista-inicio').classList.toggle('escondido', !largo && vista !== 'inicio');
  ['novo', 'pedido'].forEach(v => $('#vista-' + v).classList.toggle('escondido', v !== vista));
  $('#voltar').classList.toggle('escondido', largo || vista === 'inicio');
  desenharInicio();
  if (!largo) window.scrollTo(0, 0);
}
ecraLargo.addEventListener('change', () => mostrar(est.vista));
function abrir(id) {
  est.atual = id;
  editar = false;
  mostrar('pedido');
  desenharPedido();
  canal.enviar('consultar', id);
}
$('#voltar').onclick = () => mostrar('inicio');
$('#novo-pedido').onclick = () => { prepararFormulario(); mostrar('novo'); };

// ───────────── Ecrã inicial ─────────────
function etiqueta(estado) {
  const cls = { 'Concluído': 'ok', 'Aceite': 'azul', 'Sem proposta': 'erro', 'Cancelado': 'erro', 'Compra anulada': 'erro' }[estado] ?? 'aviso';
  return `<span class="etiqueta ${cls}">${esc(estado)}</span>`;
}
function desenharInicio() {
  const l = $('#lista');
  if (!est.ordem.length) { l.innerHTML = '<p class="nota">Ainda não fez pedidos.</p>'; return; }
  l.innerHTML = est.ordem.map(id => {
    const p = est.pedidos[id];
    const ativo = est.vista === 'pedido' && est.atual === id ? ' ativo' : '';
    return `<div class="item${ativo}" data-id="${id}" role="button" tabindex="0"><div><b>${esc(p.destino)}</b>
      <small>${hora(p.criadoEm)} · ${ocupantesTxt(p.ocupantes)}</small></div>${etiqueta(p.estado)}</div>`;
  }).join('');
  $$('.item', l).forEach(el => {
    el.onclick = () => abrir(el.dataset.id);
    el.onkeydown = ev => { if (ev.key === 'Enter' || ev.key === ' ') { ev.preventDefault(); abrir(el.dataset.id); } };
  });
}
function ocupantesTxt(n) { return n === 1 ? '1 ocupante' : `${n} ocupantes`; }
function minutos(n) { return `${n ?? '—'}<small>min</small>`; }

// ───────────── UC1.1 Criar Pedido ─────────────
let ocupantes = 1;
function prepararFormulario() {
  $('#chips-destino').innerHTML = DESTINOS.map(d => `<button type="button" class="chip">${esc(d)}</button>`).join('');
  $$('#chips-destino .chip').forEach(c => c.onclick = () => { $('#destino').value = c.textContent; marcarDestino(null); });
  seletorNovo?.definir(null);
  marcarDestino(null);
  const t = new Date(Date.now() + 45 * 60000);
  $('#chegada').value = t.toTimeString().slice(0, 5);
}
$$('[data-passo]').forEach(b => b.onclick = () => {
  ocupantes = Math.min(9, Math.max(1, ocupantes + Number(b.dataset.passo))); // RN01
  $('#ocupantes').textContent = ocupantes;
});

// ── Destino marcado no mapa ──
// O mapa só é criado quando se abre pela primeira vez. Com um ponto marcado, o pedido leva as
// coordenadas e o servidor não precisa de geocodificar o texto.
const seletores = new Set();
let pontoDestino = null;
let seletorNovo = null;
const rotuloPonto = p => `Ponto no mapa (${p.lat.toFixed(5)}, ${p.lon.toFixed(5)})`;
const ehRotuloPonto = t => /^Ponto no mapa \(/.test(t);

function marcarDestino(p) {
  pontoDestino = p;
  const campo = $('#destino'), info = $('#ponto-destino');
  if (p && (!campo.value.trim() || ehRotuloPonto(campo.value))) campo.value = rotuloPonto(p);
  if (!p && ehRotuloPonto(campo.value)) campo.value = '';
  info.classList.toggle('escondido', !p);
  info.innerHTML = p ? 'Destino marcado no mapa. <button type="button" class="ligacao-texto" id="tirar-ponto">Remover</button>' : '';
  if (p) $('#tirar-ponto').onclick = () => { seletorNovo?.definir(null); marcarDestino(null); };
}

$('#abrir-mapa').onclick = () => {
  if (!mapaDisponivel()) { aviso('O mapa não está disponível sem rede. Escreva o destino.'); return; }
  const painel = $('#painel-mapa'), abrir = painel.classList.contains('escondido');
  painel.classList.toggle('escondido', !abrir);
  $('#abrir-mapa').setAttribute('aria-expanded', abrir);
  $('#abrir-mapa span').textContent = abrir ? 'Esconder o mapa' : 'Marcar no mapa';
  if (abrir && !seletorNovo) {
    seletorNovo = seletorPonto($('#mapa-destino'), marcarDestino);
    seletores.add(seletorNovo);
    seletorNovo.zonas(zonas);
    if (pontoDestino) seletorNovo.definir(pontoDestino);
  }
};
// escrever outro destino à mão desfaz o ponto marcado
$('#destino').addEventListener('input', () => {
  if (pontoDestino && !ehRotuloPonto($('#destino').value)) { seletorNovo?.definir(null); marcarDestino(null); }
});

$('#form-pedido').onsubmit = async ev => {
  ev.preventDefault();
  const destino = $('#destino').value.trim();
  let origem;
  if ($('#origem').value === 'gps') {
    origem = await obterGps().catch(() => null); // UC1.4 FA: indisponível → introdução manual
    if (!origem) { aviso('Localização indisponível. Escolha a origem na lista.'); $('#origem').value = '41.4836,-8.3496'; return; }
  } else {
    const [lat, lon] = $('#origem').value.split(',').map(Number);
    origem = { lat, lon };
  }
  submeter({ destino, ocupantes, origem, horaChegadaPrevista: chegadaIso($('#chegada').value), destinoCoordenadas: pontoDestino });
};

function chegadaIso(hhmm) {
  if (!hhmm) return null;
  const [h, m] = hhmm.split(':').map(Number);
  const d = new Date(); d.setHours(h, m, 0, 0);
  if (d < new Date(Date.now() - 5 * 60000)) d.setDate(d.getDate() + 1);
  return d.toISOString();
}

function submeter(dados, prosseguirForaZona = false) {
  pendente = { destino: dados.destino, ocupantes: dados.ocupantes, origem: dados.origem,
    horaChegadaPrevista: dados.horaChegadaPrevista, destinoCoordenadas: dados.destinoCoordenadas || null };
  const { destino, ocupantes, origem, horaChegadaPrevista, destinoCoordenadas } = pendente;
  canal.enviar('criarPedido', null, { destino, ocupantes, origem, horaChegadaPrevista,
    ...(destinoCoordenadas ? { destinoCoordenadas } : {}), idRequerente: est.idRequerente, prosseguirForaZona });
}

function obterGps() {
  return new Promise((ok, falha) => {
    if (!navigator.geolocation) return falha();
    navigator.geolocation.getCurrentPosition(
      p => ok({ lat: p.coords.latitude, lon: p.coords.longitude, precisaoM: Math.round(p.coords.accuracy) }),
      falha, { enableHighAccuracy: true, timeout: 8000 });
  });
}

// ───────────── Pedido ─────────────
function opcaoHtml(o, principal) {
  return `
    <h3 class="opcao-titulo">${esc(o.nomeParque)} ${o.estimada ? '<span class="etiqueta aviso">Estimada</span>' : ''}
      ${o.acimaTempoMaximo ? '<span class="etiqueta erro">Acima do tempo máximo</span>' : ''}</h3>
    <div class="metrica">
      <div><b>${minutos(o.tempoTotalMin)}</b><span>Tempo total</span></div>
      <div><b>${hora(o.chegadaEstimada)}</b><span>Chegada</span></div>
      <div><b>${o.vagasLivres}</b><span>Vagas livres</span></div>
    </div>
    <dl class="detalhe">
      <dt>Carreira</dt><dd>${esc(o.carreira)} · próxima partida ${hora(o.proximaPartida)}</dd>
      <dt>Embarque</dt><dd>${esc(nomeParagem(o.paragemEmbarque))}</dd>
      <dt>Saída</dt><dd>${esc(nomeParagem(o.paragemSaida))}</dd>
      ${principal ? `<dt>Percurso</dt><dd>${o.tempoCarroMin} min de carro, ${o.esperaMin} min de espera, ${o.viagemMin} min de autocarro e ${o.tempoPeMin} min a pé</dd>` : ''}
    </dl>`;
}

function desenharPedido() {
  const p = atual();
  if (!p) return mostrar('inicio');
  const v = $('#vista-pedido');
  const partes = [];
  partes.push(`<div class="cartao"><div class="cabecalho-pedido">
      <div><h2>${esc(p.destino)}</h2><p class="nota">${ocupantesTxt(p.ocupantes)} · pedido ${p.idPedido}</p></div>${etiqueta(p.estado)}</div>
      ${p.aviso ? `<div class="caixa aviso">${esc(p.aviso)}</div>` : ''}</div>`);

  const aCalcular = ['Submetido'].includes(p.estado) && !p.proposta && !p.erro;
  if (aCalcular)
    partes.push(`<div class="cartao a-calcular"><span class="girar" aria-hidden="true"></span>
      <div><b>Pedido recebido.</b> Estamos a procurar o melhor parque.
      <p class="nota">A proposta aparece aqui assim que estiver pronta.</p></div></div>`);

  if (p.erro && p.estado === 'Sem proposta') partes.push(erroHtml(p));

  if (p.proposta && ['Submetido', 'Proposta apresentada'].includes(p.estado)) partes.push(propostaHtml(p, p.proposta, false));
  if (p.novaProposta && p.estado === 'Aceite') partes.push(propostaHtml(p, p.novaProposta, true));

  if (p.estado === 'Aceite' && p.aceite) partes.push(aceiteHtml(p));
  if (p.compra?.fase) partes.push(compraHtml(p));
  if (p.titulos?.length) partes.push(titulosHtml(p));

  v.innerHTML = partes.join('');
  ligarAcoes(p);
}

function erroHtml(p) {
  const e = p.erro;
  let extra = '';
  if (e.codigoErro === 'FORA_ZONA_RESTRITA')
    extra = `<div class="acoes"><button data-acao="prosseguir">Prosseguir mesmo assim</button><button class="sec" data-acao="novo">Outro destino</button></div>`;
  else if (e.sugestoes?.length)
    extra = `<p class="nota">Sugestões:</p><div class="chips">${e.sugestoes.map(s => `<button class="chip" data-sugestao="${esc(s)}">${esc(s)}</button>`).join('')}</div>`;
  else
    extra = `<div class="acoes"><button class="sec" data-acao="repetir">Tentar de novo</button></div>`;
  return `<div class="cartao"><div class="caixa erro">${esc(e.mensagem)}</div>${extra}</div>`;
}

function propostaHtml(p, prop, nova) {
  const alts = (prop.alternativas || []).map((o, i) => `
    <div class="alternativa"><div><b>${esc(o.nomeParque)}</b> · ${esc(o.carreira)}<br><small>${o.tempoTotalMin} min · chegada ${hora(o.chegadaEstimada)} · ${o.vagasLivres} vagas</small></div>
    <button class="sec" data-aceitar="${i + 1}" data-proposta="${prop.idProposta}">Escolher</button></div>`).join('');
  const relaxado = prop.alternativa ? `<div class="caixa info">Nenhum parque cumpria todos os critérios; esta é uma alternativa com critérios relaxados
      ${prop.criteriosRelaxados?.aviso ? '– ' + esc(prop.criteriosRelaxados.aviso) : ''}.</div>` : '';
  const estimada = prop.estimada ? `<div class="caixa aviso"><b>Proposta estimada.</b> ${esc(prop.motivoEstimativa || '')}</div>` : '';
  return `<div class="cartao proposta-principal">
      <h2>${nova ? 'Nova proposta' : 'Proposta'}</h2>${estimada}${relaxado}
      ${opcaoHtml(prop.proposta, true)}
      <p class="nota">As vagas indicadas não ficam reservadas. Proposta válida até às ${hora(prop.validaAte)}.</p>
      <div class="acoes">
        <button data-aceitar="0" data-proposta="${prop.idProposta}">Aceitar</button>
        ${nova ? '<button class="sec" data-acao="manter">Manter a anterior</button>' : '<button class="perigo" data-acao="eliminar">Cancelar pedido</button>'}
      </div>
      ${alts ? `<h3>Alternativas</h3>${alts}` : ''}
    </div>`;
}

function aceiteHtml(p) {
  const o = p.aceite.parque || {};
  const destinoMapa = o.posicaoParque ? `${o.posicaoParque.lat},${o.posicaoParque.lon}` : encodeURIComponent(o.nomeParque || '');
  const emCompra = p.compra?.fase && !['anulada', 'falhou', 'semPresenca'].includes(p.compra.fase);
  return `<div class="cartao">
      <h2>Pedido aceite</h2>
      ${opcaoHtml(o, true)}
      <div class="acoes">
        <a class="botao sec" target="_blank" rel="noopener" href="https://www.google.com/maps/dir/?api=1&destination=${destinoMapa}">Navegar até ao parque</a>
        ${emCompra ? '' : '<button data-acao="comprar">Cheguei ao parque: comprar títulos</button>'}
      </div>
      ${emCompra ? '' : `<div class="acoes"><button class="sec" data-acao="editar">Editar</button><button class="perigo" data-acao="eliminar">Eliminar</button></div>`}
      ${editar ? `<form id="form-editar" style="margin-top:10px">
          <label>Novo destino</label><input name="destino" value="${esc(p.destino)}">
          ${mapaDisponivel() ? `<div class="mapa-barra"><button type="button" class="sec" data-acao="mapaEditar">Marcar no mapa</button></div>
          <div id="mapa-editar" class="mapa escondido" role="application" aria-label="Mapa para marcar o novo destino"></div>` : ''}
          <label>Ocupantes</label><input name="ocupantes" type="number" min="1" max="9" value="${p.ocupantes}">
          <div class="acoes"><button type="submit">Recalcular proposta</button><button type="button" class="sec" data-acao="fecharEditar">Fechar</button></div>
        </form>` : ''}
    </div>`;
}

function compraHtml(p) {
  const c = p.compra;
  const passos = [['presenca', 'Confirmar presença no parque'], ['codigo', 'Obter código promocional'],
    ['resumo', 'Preço e confirmação'], ['pagamento', 'Pagamento'], ['concluida', 'Títulos emitidos']];
  const ordem = { presenca: 0, qr: 0, codigo: 1, resumo: 2, pagamento: 3, concluida: 4 };
  const i = ordem[c.fase] ?? -1;
  const lista = `<ol class="passos">${passos.map(([, t], k) => `<li class="${k < i || c.fase === 'concluida' ? 'feito' : k === i ? 'atual' : ''}">${t}</li>`).join('')}</ol>`;
  let corpo = '';
  if (c.fase === 'presenca') corpo = '<p><span class="girar"></span>&ensp;A confirmar a presença…</p>';
  if (c.fase === 'qr') corpo = `<div class="caixa aviso">${esc(c.motivo || '')}</div>
      <p>Leia o QR code afixado na paragem do parque.</p>
      <video id="camara" class="escondido" playsinline muted></video>
      <div class="acoes"><button class="sec" data-acao="camara">Ler com a câmara</button></div>
      <form id="form-qr" class="acoes"><input name="codigo" placeholder="ou introduza o código, ex.: PPR-QR:PG-PNT-01"><button type="submit">Validar</button></form>
      <p class="nota">Demonstração:</p><div class="chips">
        <button class="chip" data-qr="PPR-QR:${esc(p.aceite?.parque?.paragemEmbarque)}">QR da paragem do parque</button>
        <button class="chip" data-qr="PPR-QR:PG-TOU-01">QR de outra paragem</button>
        <button class="chip" data-acao="desistir">Desistir</button></div>`;
  if (c.fase === 'codigo') corpo = `<div class="caixa ok">Presença confirmada (${esc(c.presenca?.metodo || '')}${c.presenca?.distanciaM != null ? `, a ${c.presenca.distanciaM} m` : ''}).</div>
      <p><span class="girar"></span>&ensp;A obter o código promocional e o preço…</p>`;
  if (c.fase === 'resumo') {
    const r = c.resumo || {};
    corpo = `${c.mensagem ? `<div class="caixa erro">${esc(c.mensagem)}</div>` : ''}
      <dl class="detalhe"><dt>Títulos</dt><dd>${r.nTitulos} × ${euros(r.precoUnitario)} (um por ocupante)</dd>
      <dt>Carreira</dt><dd>${esc(r.carreira)}</dd>
      <dt>Código</dt><dd>${r.codigo ? `${esc(r.codigo)} (−${r.descontoPercent}%)` : 'sem desconto'}</dd>
      <dt>Desconto</dt><dd>${euros(r.desconto)}</dd><dt>Total</dt><dd><b>${euros(r.precoTotal)}</b></dd></dl>
      <label>Meio de pagamento</label><select id="meio"><option value="MBWAY">MB WAY</option><option value="CARTAO">Cartão bancário</option><option value="APPLE_PAY">Apple Pay</option></select>
      <div class="acoes"><button data-acao="pagar">Confirmar compra</button><button class="sec" data-acao="desistir">Desistir</button></div>`;
  }
  if (c.fase === 'pagamento') corpo = '<p><span class="girar"></span>&ensp;<b>A processar a compra…</b> Os títulos aparecem aqui em poucos segundos.</p>';
  if (['anulada', 'falhou', 'semPresenca'].includes(c.fase))
    corpo = `<div class="caixa erro">${esc(c.mensagem)}</div><div class="acoes"><button class="sec" data-acao="comprar">Tentar de novo</button></div>`;
  if (c.fase === 'concluida') corpo = '<div class="caixa ok">Compra concluída. Boa viagem!</div>';
  return `<div class="cartao"><h2>Compra de títulos</h2>${lista}${corpo}</div>`;
}

function titulosHtml(p) {
  return `<div class="cartao"><h2>Títulos de transporte</h2>
    <p class="nota">Ficam guardados neste dispositivo e podem ser mostrados sem rede.</p>
    <div class="titulos">${p.titulos.map((t, i) => `<div class="titulo">${qrSvg(t.qrCode)}<b>Ocupante ${i + 1}</b><code>${esc(t.idTitulo)}</code></div>`).join('')}</div></div>`;
}

function ligarAcoes(p) {
  const v = $('#vista-pedido');
  $$('[data-aceitar]', v).forEach(b => b.onclick = () => {
    canal.enviar('aceitar', p.idPedido, { idProposta: b.dataset.proposta, opcao: Number(b.dataset.aceitar) });
    b.disabled = true;
  });
  $$('[data-sugestao]', v).forEach(b => b.onclick = () => { submeter({ ...p, destino: b.dataset.sugestao }); });
  $$('[data-qr]', v).forEach(b => b.onclick = () => canal.enviar('lerQR', p.idPedido, { codigo: b.dataset.qr }));
  const acoes = {
    prosseguir: () => submeter(p, true),
    novo: () => { prepararFormulario(); $('#destino').value = ''; mostrar('novo'); },
    repetir: () => submeter(p),
    eliminar: () => { if (confirm('Eliminar este pedido?')) canal.enviar('eliminar', p.idPedido); },
    manter: () => { p.novaProposta = null; guardar(); desenharPedido(); },
    editar: () => { editar = true; desenharPedido(); },
    fecharEditar: () => { editar = false; desenharPedido(); },
    mapaEditar: () => {
      const el = $('#mapa-editar', v);
      if (!el.classList.toggle('escondido') && !el._seletor) {
        const campo = $('#form-editar', v).destino;
        el._seletor = seletorPonto(el, q => { pontoEdicao = q; if (q) campo.value = rotuloPonto(q); });
        el._seletor.zonas(zonas);
        if (p.destinoCoordenadas) el._seletor.definir(p.destinoCoordenadas);
      }
    },
    comprar: () => { p.compra = { fase: 'presenca' }; guardar(); canal.enviar('comprarTitulos', p.idPedido); desenharPedido(); },
    desistir: () => { canal.enviar('cancelarCompra', p.idPedido); },
    pagar: () => {
      p.compra.fase = 'pagamento'; p.compra.mensagem = null; guardar();
      canal.enviar('confirmarPagamento', p.idPedido, { meioPagamento: $('#meio').value });
      desenharPedido();
    },
    camara: () => lerCamara(p),
  };
  $$('[data-acao]', v).forEach(b => b.onclick = () => acoes[b.dataset.acao]?.());
  const fe = $('#form-editar', v);
  if (fe) fe.onsubmit = ev => {
    ev.preventDefault();
    const destino = fe.destino.value.trim(), ocup = Number(fe.ocupantes.value);
    const coords = pontoEdicao && destino === rotuloPonto(pontoEdicao) ? { destinoCoordenadas: pontoEdicao } : {};
    p.edicao = { destino, ocupantes: ocup, destinoCoordenadas: coords.destinoCoordenadas || null };
    canal.enviar('editar', p.idPedido, { destino, ocupantes: ocup, ...coords });
    pontoEdicao = null; editar = false; guardar(); desenharPedido();
  };
  const fq = $('#form-qr', v);
  if (fq) fq.onsubmit = ev => { ev.preventDefault(); canal.enviar('lerQR', p.idPedido, { codigo: fq.codigo.value.trim() }); };
}

// ───────────── UC4.1 / UC1.4: localização com consentimento ─────────────
function pedirLocalizacao(p) {
  const parque = p.aceite?.parque?.posicaoParque;
  $('#modal-conteudo').innerHTML = `
    <h2>Confirmar presença no parque</h2>
    <p>Para libertar o código promocional, precisamos de confirmar que está no parque escolhido.
       A localização é usada só agora e não fica guardada.</p>
    <div class="acoes">
      <button data-l="gps">Usar a localização deste dispositivo</button>
      ${parque ? '<button class="sec" data-l="parque">Demonstração: estou no parque</button>' : ''}
      ${parque ? '<button class="sec" data-l="longe">Demonstração: estou a 2 km do parque</button>' : ''}
      <button class="perigo" data-l="recusar">Não autorizar</button>
    </div>`;
  $('#modal').classList.remove('escondido');
  const enviar = d => { canal.enviar('localizacao', p.idPedido, d); fecharModal(); };
  $$('[data-l]', $('#modal')).forEach(b => b.onclick = async () => {
    switch (b.dataset.l) {
      case 'gps': {
        const g = await obterGps().catch(() => null);
        enviar(g ? { disponivel: true, consentimento: true, ...g } : { disponivel: false, consentimento: true });
        break;
      }
      case 'parque': enviar({ disponivel: true, consentimento: true, lat: parque.lat + 0.0002, lon: parque.lon + 0.0002, precisaoM: 12 }); break;
      case 'longe': enviar({ disponivel: true, consentimento: true, lat: parque.lat + 0.018, lon: parque.lon, precisaoM: 15 }); break;
      default: enviar({ disponivel: false, consentimento: false });
    }
  });
}
function fecharModal() { $('#modal').classList.add('escondido'); }

async function lerCamara(p) {
  if (!('BarcodeDetector' in window)) { aviso('Este navegador não lê QR codes; introduza o código.'); return; }
  const video = $('#camara');
  try {
    const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
    video.srcObject = stream; video.classList.remove('escondido'); await video.play();
    const det = new window.BarcodeDetector({ formats: ['qr_code'] });
    const ciclo = async () => {
      const r = await det.detect(video).catch(() => []);
      if (r.length) {
        stream.getTracks().forEach(t => t.stop());
        canal.enviar('lerQR', p.idPedido, { codigo: r[0].rawValue });
      } else if (video.isConnected) requestAnimationFrame(ciclo);
    };
    ciclo();
  } catch { aviso('Sem acesso à câmara.'); }
}

mostrar('inicio');
