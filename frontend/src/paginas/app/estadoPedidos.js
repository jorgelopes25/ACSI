// Estado da App: os pedidos do utilizador, guardados no dispositivo (localStorage).
//
// Tudo o que muda o estado passa pelo reducer `pedidosReducer`. As mensagens que chegam do Gateway
// são aplicadas em `aplicarMensagem`: para mudar o que a App faz com uma mensagem, é aqui que se mexe.

const GUARDAR = 'parkride.app.v1';

export function estadoInicial() {
  let e = null;
  try { e = JSON.parse(localStorage.getItem(GUARDAR) || 'null'); } catch { /* estado corrompido: recomeça */ }
  e ||= { pedidos: {}, ordem: [] };
  e.idRequerente ||= 'REQ-' + Math.random().toString(36).slice(2, 8).toUpperCase();
  for (const p of Object.values(e.pedidos)) delete p.mensagens; // versões antigas guardavam um registo no ecrã
  return e;
}

export function guardar(estado) {
  localStorage.setItem(GUARDAR, JSON.stringify(estado));
}

/** A opção escolhida numa proposta: 0 é a principal, 1..n as alternativas. */
export const opcaoDe = (prop, i) => (!i ? prop.proposta : (prop.alternativas || [])[i - 1]);

/** Fases da compra em que o pedido já não pode ser editado nem eliminado pela App. */
export const emCompra = p => !!p.compra?.fase && !['anulada', 'falhou', 'semPresenca'].includes(p.compra.fase);

/**
 * Aplica uma mensagem do Gateway a uma cópia do pedido e devolve-a.
 * Não tem efeitos secundários: avisos no ecrã e janelas são tratados em PaginaApp.
 */
export function aplicarMensagem(pedido, m) {
  const p = structuredClone(pedido);
  const d = m.dados || {};
  p.compra ||= {};
  switch (m.tipo) {
    case 'pedidoRecebido':
      p.estado = 'Submetido';
      break;
    case 'proposta':
      // com o pedido já aceite, uma proposta nova (edição ou evento municipal) fica à espera de decisão
      if (p.estado === 'Aceite') p.novaProposta = d;
      else { p.proposta = d; p.estado = 'Proposta apresentada'; p.erro = null; }
      break;
    case 'erro':
      if (p.estado === 'Aceite') p.aviso = d.mensagem;
      else { p.erro = d; p.estado = 'Sem proposta'; }
      break;
    case 'pedidoAceite':
      p.estado = 'Aceite';
      p.aceite = d;
      if (p.novaProposta && p.novaProposta.idProposta === d.idProposta) { p.proposta = p.novaProposta; p.novaProposta = null; }
      if (p.edicao) { Object.assign(p, p.edicao); p.edicao = null; }
      p.aviso = null;
      break;
    case 'propostaExpirada':
      p.proposta = null;
      if (p.estado !== 'Aceite') p.estado = 'Submetido';
      break;
    case 'pedidoCancelado':
      p.estado = 'Cancelado';
      break;
    case 'pedidoAfetadoPorEvento':
      p.aviso = d.mensagem;
      break;
    case 'estadoPedido': // resposta a "consultar": o servidor é a fonte de verdade
      p.estado = d.estado;
      if (d.proposta) p.proposta = d.proposta;
      if (d.estado === 'Aceite' && d.proposta && !p.aceite)
        p.aceite = { idProposta: d.id_proposta, opcao: d.opcao, parque: opcaoDe(d.proposta, d.opcao) };
      break;
    case 'compraRecusada':
      p.compra = {};
      break;
    case 'pedirLeituraQR':
      p.compra = { ...p.compra, fase: 'qr', motivo: d.motivo };
      break;
    case 'presencaConfirmada':
      p.compra = { ...p.compra, fase: 'codigo', presenca: d };
      break;
    case 'presencaNaoConfirmada':
      p.compra = { ...p.compra, fase: 'semPresenca', mensagem: d.motivo };
      break;
    case 'avisoCompra':
      p.compra = { ...p.compra, notas: [...(p.compra.notas || []), d.mensagem] };
      break;
    case 'resumoCompra':
      p.compra = { ...p.compra, fase: 'resumo', resumo: d };
      break;
    case 'pagamentoRecusado':
      p.compra = { ...p.compra, fase: 'resumo', mensagem: 'Pagamento recusado: ' + d.motivo };
      break;
    case 'titulosEmitidos':
      p.compra = { ...p.compra, fase: 'concluida' };
      p.titulos = d.titulos;
      p.estado = 'Concluído';
      break;
    case 'compraAnulada':
      p.compra = { ...p.compra, fase: 'anulada', mensagem: d.mensagem };
      p.estado = 'Compra anulada';
      break;
    case 'compraFalhou':
      p.compra = { ...p.compra, fase: 'falhou', mensagem: d.motivo };
      break;
    case 'compraCancelada':
      p.compra = {};
      break;
    default:
      break;
  }
  return p;
}

/** Texto a mostrar num aviso temporário para certas mensagens (ou null). */
export function avisoDaMensagem(m) {
  const d = m.dados || {};
  switch (m.tipo) {
    case 'propostaExpirada': return d.mensagem;
    case 'edicaoRecebida': return 'Edição recebida. A calcular uma nova proposta…';
    case 'aceitacaoRecusada': case 'edicaoRecusada': case 'eliminacaoRecusada': case 'compraRecusada': return d.motivo;
    case 'avisoCompra': return d.mensagem;
    default: return null;
  }
}

/**
 * Ações do reducer:
 *  { tipo: 'mensagem', m }               mensagem do Gateway
 *  { tipo: 'novo', pedido }              pedido acabado de submeter
 *  { tipo: 'alterar', idPedido, dados }  mudança local (p. ex. fase da compra, manter proposta anterior)
 */
export function pedidosReducer(estado, acao) {
  switch (acao.tipo) {
    case 'novo':
      return {
        ...estado,
        pedidos: { ...estado.pedidos, [acao.pedido.idPedido]: acao.pedido },
        ordem: [acao.pedido.idPedido, ...estado.ordem.filter(id => id !== acao.pedido.idPedido)],
      };
    case 'mensagem': {
      const atual = estado.pedidos[acao.m.idPedido];
      if (!atual) return estado;
      return { ...estado, pedidos: { ...estado.pedidos, [atual.idPedido]: aplicarMensagem(atual, acao.m) } };
    }
    case 'alterar': {
      const atual = estado.pedidos[acao.idPedido];
      if (!atual) return estado;
      const dados = typeof acao.dados === 'function' ? acao.dados(atual) : acao.dados;
      return { ...estado, pedidos: { ...estado.pedidos, [atual.idPedido]: { ...atual, ...dados } } };
    }
    default:
      return estado;
  }
}
