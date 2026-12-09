// Testes ponta a ponta dos cenários do relatório M2, contra o sistema a correr (docker compose up).
//   node testes-e2e/cenarios.mjs            → C1, C3 (sucesso, emissão parcial, QR, RNF08) e fluxos alternativos
//   node testes-e2e/cenarios.mjs --tudo     → também C2 (MAP em baixo, ~70 s), F7 e UC6.5
// Requer Node 22+ (WebSocket global).
const BASE = process.env.PARKRIDE_URL || 'http://localhost:8000';
const WS = BASE.replace(/^http/, 'ws') + '/ws';
const TUDO = process.argv.includes('--tudo');
const TAIPAS = { lat: 41.4836, lon: -8.3496 };
let falhas = 0;

function cliente() {
  const ws = new WebSocket(WS);
  const recebidas = [];
  const espera = [];
  ws.onmessage = ev => {
    const m = JSON.parse(ev.data);
    recebidas.push(m);
    espera.slice().forEach(e => { if (e.pred(m)) { espera.splice(espera.indexOf(e), 1); clearTimeout(e.t); e.ok(m); } });
  };
  const aberto = new Promise(ok => { ws.onopen = ok; });
  return {
    aberto,
    enviar: (acao, idPedido, dados = {}) => ws.send(JSON.stringify({ acao, idPedido, dados })),
    esperar(pred, ms = 8000, descricao = '') {
      const ja = recebidas.find(pred);
      if (ja) { recebidas.splice(recebidas.indexOf(ja), 1); return Promise.resolve(ja); }
      return new Promise((ok, falha) => {
        const e = { pred, ok: m => { recebidas.splice(recebidas.indexOf(m), 1); ok(m); } };
        e.t = setTimeout(() => { espera.splice(espera.indexOf(e), 1); falha(new Error('timeout à espera de ' + descricao)); }, ms);
        espera.push(e);
      });
    },
    fechar: () => ws.close(),
  };
}

const tipo = (t, id) => m => m.tipo === t && (!id || m.idPedido === id);
const sim = (k, ativa) => fetch(`${BASE}/sim/falhas/${k}?ativa=${ativa}`, { method: 'POST' }).then(r => r.json());

async function teste(nome, f) {
  const t0 = Date.now();
  try {
    await f();
    console.log(`✔ ${nome} (${Date.now() - t0} ms)`);
  } catch (e) {
    falhas++;
    console.log(`✘ ${nome}: ${e.message}`);
  }
}
function confirmar(cond, msg) { if (!cond) throw new Error(msg); }

async function criarPedido(c, destino, ocupantes = 3, extra = {}) {
  c.enviar('criarPedido', null, { idRequerente: 'REQ-E2E', origem: TAIPAS, destino, ocupantes,
    horaChegadaPrevista: new Date(Date.now() + 45 * 60000).toISOString(), ...extra });
  const s = await c.esperar(tipo('pedidoSubmetido'), 5000, 'pedidoSubmetido');
  return s.idPedido;
}

async function pedidoAceite(c, destino = 'Largo da Oliveira, Guimarães', ocupantes = 3) {
  const id = await criarPedido(c, destino, ocupantes);
  const p = await c.esperar(tipo('proposta', id), 10000, 'proposta');
  c.enviar('aceitar', id, { idProposta: p.dados.idProposta, opcao: 0 });
  await c.esperar(tipo('pedidoAceite', id), 5000, 'pedidoAceite');
  return { id, proposta: p.dados };
}

async function comprar(c, id, posicao) {
  c.enviar('comprarTitulos', id);
  await c.esperar(tipo('pedirLocalizacao', id), 5000, 'pedirLocalizacao');
  c.enviar('localizacao', id, { disponivel: true, consentimento: true, lat: posicao.lat + 0.0002, lon: posicao.lon, precisaoM: 10 });
  await c.esperar(tipo('presencaConfirmada', id), 5000, 'presencaConfirmada');
  const r = await c.esperar(tipo('resumoCompra', id), 8000, 'resumoCompra');
  c.enviar('confirmarPagamento', id, { meioPagamento: 'MBWAY' });
  return r.dados;
}

const c = cliente();
await c.aberto;

await teste('C1 – criar pedido, receber «pedido recebido» e proposta em ≤ 5 s, aceitar', async () => {
  const t0 = Date.now();
  const id = await criarPedido(c, 'Largo da Oliveira, Guimarães', 3);
  await c.esperar(tipo('pedidoRecebido', id), 3000, 'pedidoRecebido');
  const p = await c.esperar(tipo('proposta', id), 10000, 'proposta');
  const ms = Date.now() - t0;
  confirmar(ms <= 5000, `proposta em ${ms} ms (RNF01)`);
  confirmar(p.dados.proposta?.tempoTotalMin <= 45, 'tempo total acima do máximo');
  confirmar(p.dados.estimada === false, 'proposta não devia ser estimada');
  c.enviar('aceitar', id, { idProposta: p.dados.idProposta, opcao: 0 });
  const a = await c.esperar(tipo('pedidoAceite', id), 5000, 'pedidoAceite');
  confirmar(a.dados.estado === 'Aceite', 'estado');
  console.log(`   ${id}: ${p.dados.proposta.nomeParque} + ${p.dados.proposta.carreira}, ${p.dados.proposta.tempoTotalMin} min, ${ms} ms`);
});

await teste('FA5 – ocupantes fora de 1..9 → erro (RN01)', async () => {
  const id = await criarPedido(c, 'Largo da Oliveira, Guimarães', 12);
  const e = await c.esperar(tipo('erro', id), 5000, 'erro');
  confirmar(e.dados.codigoErro === 'OCUPANTES_INVALIDOS', e.dados.codigoErro);
});

await teste('FA2 – destino ambíguo → sugestões', async () => {
  const id = await criarPedido(c, 'Rua de Santo António');
  const e = await c.esperar(tipo('erro', id), 5000, 'erro');
  confirmar(e.dados.codigoErro === 'DESTINO_AMBIGUO' && e.dados.sugestoes.length === 2, JSON.stringify(e.dados));
});

await teste('FA4 – destino fora de zona restrita → aviso; prosseguir gera proposta', async () => {
  const id = await criarPedido(c, 'Universidade do Minho Azurém, Guimarães');
  const e = await c.esperar(tipo('erro', id), 5000, 'erro');
  confirmar(e.dados.codigoErro === 'FORA_ZONA_RESTRITA', e.dados.codigoErro);
  const id2 = await criarPedido(c, 'Universidade do Minho Azurém, Guimarães', 3, { prosseguirForaZona: true });
  await c.esperar(tipo('proposta', id2), 10000, 'proposta');
});

await teste('Mapa – destino marcado no mapa: F2 usa as coordenadas sem geocodificar o texto', async () => {
  // ponto dentro do Centro Histórico de Guimarães, com um texto que o Google Maps não reconheceria
  const id = await criarPedido(c, 'Ponto no mapa (41.44477, -8.29468)', 2, { destinoCoordenadas: { lat: 41.44477, lon: -8.29468 } });
  const p = await c.esperar(m => m.idPedido === id && ['proposta', 'erro'].includes(m.tipo), 10000, 'proposta');
  confirmar(p.tipo === 'proposta', 'esperava proposta, veio ' + JSON.stringify(p.dados));
  // fora de todas as zonas: o aviso FA4 continua a funcionar com destino marcado no mapa
  const id2 = await criarPedido(c, 'Ponto no mapa (41.55000, -8.60000)', 2, { destinoCoordenadas: { lat: 41.55, lon: -8.6 } });
  const e = await c.esperar(tipo('erro', id2), 5000, 'erro');
  confirmar(e.dados.codigoErro === 'FORA_ZONA_RESTRITA', e.dados.codigoErro);
});

await teste('UC1.2 – editar pedido aceite recalcula pela fonte do pipeline', async () => {
  const { id } = await pedidoAceite(c);
  c.enviar('editar', id, { ocupantes: 2, destino: 'Castelo de Guimarães' });
  await c.esperar(tipo('edicaoRecebida', id), 5000, 'edicaoRecebida');
  const p = await c.esperar(tipo('proposta', id), 10000, 'nova proposta');
  c.enviar('aceitar', id, { idProposta: p.dados.idProposta, opcao: 0 });
  await c.esperar(tipo('pedidoAceite', id), 5000, 'pedidoAceite');
  c.enviar('consultar', id);
  const est = await c.esperar(tipo('estadoPedido', id), 5000, 'estadoPedido');
  confirmar(est.dados.ocupantes === 2 && est.dados.destino === 'Castelo de Guimarães', JSON.stringify(est.dados));
});

await teste('UC1.3 – eliminar pedido sem títulos → Cancelado', async () => {
  const { id } = await pedidoAceite(c);
  c.enviar('eliminar', id);
  await c.esperar(tipo('pedidoCancelado', id), 5000, 'pedidoCancelado');
});

await teste('C3 – compra no parque (GPS dentro do raio D): 3 títulos com QR assinado', async () => {
  const { id, proposta } = await pedidoAceite(c);
  const r = await comprar(c, id, proposta.proposta.posicaoParque);
  confirmar(r.nTitulos === 3 && r.codigo, 'resumo: ' + JSON.stringify(r));
  const t = await c.esperar(tipo('titulosEmitidos', id), 10000, 'titulosEmitidos');
  confirmar(t.dados.titulos.length === 3 && t.dados.titulos.every(x => x.qrCode.includes('sig=')), 'títulos');
  c.enviar('eliminar', id);
  const rec = await c.esperar(tipo('eliminacaoRecusada', id), 5000, 'eliminacaoRecusada');
  confirmar(rec, 'devia recusar eliminar pedido concluído');
});

await teste('C3 – emissão parcial (k < n) → compra anulada e reembolso (RNF07)', async () => {
  const { id, proposta } = await pedidoAceite(c);
  await sim('emissaoParcial', true);
  try {
    await comprar(c, id, proposta.proposta.posicaoParque);
    const a = await c.esperar(tipo('compraAnulada', id), 10000, 'compraAnulada');
    confirmar(Number(a.dados.reembolso) > 0, 'reembolso');
  } finally { await sim('emissaoParcial', false); }
});

await teste('UC4.2 – fora do raio D → leitura do QR code da paragem', async () => {
  const { id, proposta } = await pedidoAceite(c);
  c.enviar('comprarTitulos', id);
  await c.esperar(tipo('pedirLocalizacao', id), 5000, 'pedirLocalizacao');
  const pos = proposta.proposta.posicaoParque;
  c.enviar('localizacao', id, { disponivel: true, consentimento: true, lat: pos.lat + 0.02, lon: pos.lon });
  await c.esperar(tipo('pedirLeituraQR', id), 5000, 'pedirLeituraQR');
  c.enviar('lerQR', id, { codigo: 'PPR-QR:' + proposta.proposta.paragemEmbarque });
  const p = await c.esperar(tipo('presencaConfirmada', id), 5000, 'presencaConfirmada');
  confirmar(p.dados.metodo === 'QR', 'método');
  c.enviar('cancelarCompra', id);
});

await teste('RNF08 – resposta de pagamento perdida: retentativa com a mesma chave, 1 cobrança', async () => {
  const { id, proposta } = await pedidoAceite(c);
  await sim('respostaPagamentoPerdida', true);
  try {
    await comprar(c, id, proposta.proposta.posicaoParque);
    await c.esperar(tipo('titulosEmitidos', id), 15000, 'titulosEmitidos');
    const est = await fetch(`${BASE}/sim/estado`).then(r => r.json());
    confirmar(est.cobrancasPorChave[id] === 1, 'cobranças: ' + est.cobrancasPorChave[id]);
  } finally { await sim('respostaPagamentoPerdida', false); }
});

await teste('DA4 – Google Maps em baixo: F2 responde «tente mais tarde» dentro do prazo', async () => {
  await sim('googleIndisponivel', true);
  try {
    const t0 = Date.now();
    const id = await criarPedido(c, 'Largo da Oliveira, Guimarães');
    const e = await c.esperar(tipo('erro', id), 8000, 'erro');
    confirmar(e.dados.codigoErro === 'TENTE_MAIS_TARDE' && Date.now() - t0 <= 5000, e.dados.codigoErro + ' ' + (Date.now() - t0));
  } finally { await sim('googleIndisponivel', false); }
});

if (TUDO) {
  await teste('UC6.5 – evento bloqueia o parque de um pedido aceite → notificação e nova proposta', async () => {
    const { id, proposta } = await pedidoAceite(c);
    const portal = cliente();
    await portal.aberto;
    portal.enviar('entrarMunicipal', null, { token: 'municipio-demo' });
    await portal.esperar(tipo('entradaMunicipal'), 5000, 'entradaMunicipal');
    const agora = Date.now();
    const evento = { nome: 'Evento E2E', inicio: new Date(agora).toISOString(), fim: new Date(agora + 3 * 3600e3).toISOString(),
      efeito: 'bloquear', parquesAfetados: [proposta.proposta.idParque], confirmar: true };
    portal.enviar('criarEvento', null, evento);
    const op = await portal.esperar(m => m.tipo === 'operacaoMunicipal' && m.dados.operacao === 'criarEvento', 8000, 'operacaoMunicipal');
    confirmar(op.dados.ok, op.dados.mensagem);
    await c.esperar(tipo('pedidoAfetadoPorEvento', id), 8000, 'pedidoAfetadoPorEvento');
    const nova = await c.esperar(tipo('proposta', id), 10000, 'nova proposta');
    confirmar(nova.dados.proposta.idParque !== proposta.proposta.idParque, 'a nova proposta usa o parque bloqueado');
    const est = await portal.esperar(tipo('estadoMunicipal'), 5000, 'estadoMunicipal');
    const ev = est.dados.eventos.find(e => e.nome === 'Evento E2E');
    portal.enviar('eliminarEvento', null, { idEvento: ev.idEvento });
    await portal.esperar(m => m.tipo === 'operacaoMunicipal' && m.dados.operacao === 'eliminarEvento', 8000, 'eliminar');
    portal.fechar();
  });

  await teste('F7 – parques próximos cheios → alternativa no raio alargado R', async () => {
    await sim('parquesProximosCheios', true);
    try {
      await new Promise(r => setTimeout(r, 35000)); // próxima leitura do MAP (≤ 30 s)
      const id = await criarPedido(c, 'Largo da Oliveira, Guimarães');
      const p = await c.esperar(tipo('proposta', id), 10000, 'proposta');
      confirmar(p.dados.alternativa === true && p.dados.proposta.idParque === 'PK-TAI', JSON.stringify(p.dados.proposta));
    } finally { await sim('parquesProximosCheios', false); }
  });

  await teste('C2 – MAP indisponível: proposta «estimada» em ≤ 5 s com a última leitura válida', async () => {
    await sim('mapIndisponivel', true);
    try {
      await new Promise(r => setTimeout(r, 70000)); // a última leitura passa os 60 s (RNF02)
      const t0 = Date.now();
      const id = await criarPedido(c, 'Largo da Oliveira, Guimarães');
      const p = await c.esperar(tipo('proposta', id), 10000, 'proposta');
      const ms = Date.now() - t0;
      confirmar(p.dados.estimada === true && ms <= 5000, `estimada=${p.dados.estimada}, ${ms} ms`);
      console.log(`   ${p.dados.motivoEstimativa}`);
    } finally { await sim('mapIndisponivel', false); }
  });
}

c.fechar();
console.log(falhas ? `\n${falhas} teste(s) falharam` : '\nTodos os testes passaram');
process.exit(falhas ? 1 : 0);
