// Ligação ao Gateway de eventos (DA6): WebSocket com reconexão; comandos saem, respostas chegam por push.
export class Canal {
  constructor(aoReceber, aoMudarEstado) {
    this.aoReceber = aoReceber;
    this.aoMudarEstado = aoMudarEstado || (() => {});
    this.fila = [];
    this.aoLigar = [];
    this.ligar();
  }
  ligar() {
    const proto = location.protocol === 'https:' ? 'wss' : 'ws';
    this.ws = new WebSocket(`${proto}://${location.host}/ws`);
    this.ws.onopen = () => {
      this.aoMudarEstado(true);
      this.aoLigar.forEach(f => f());
      this.fila.splice(0).forEach(m => this.ws.send(m));
    };
    this.ws.onclose = () => { this.aoMudarEstado(false); setTimeout(() => this.ligar(), 1500); };
    this.ws.onmessage = ev => { try { this.aoReceber(JSON.parse(ev.data)); } catch (e) { console.error(e); } };
  }
  enviar(acao, idPedido, dados = {}) {
    const m = JSON.stringify({ acao, idPedido, dados });
    if (this.ws.readyState === WebSocket.OPEN) this.ws.send(m); else this.fila.push(m);
  }
  quandoLigar(f) { this.aoLigar.push(f); if (this.ws.readyState === WebSocket.OPEN) f(); }
}

export const $ = (s, el = document) => el.querySelector(s);
export const $$ = (s, el = document) => [...el.querySelectorAll(s)];

export function esc(v) {
  return String(v ?? '').replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

export function hora(iso) {
  if (!iso) return '—';
  return new Date(iso).toLocaleTimeString('pt-PT', { hour: '2-digit', minute: '2-digit' });
}

export function dataHora(iso) {
  if (!iso) return '—';
  return new Date(iso).toLocaleString('pt-PT', { dateStyle: 'short', timeStyle: 'short' });
}

export function euros(v) {
  return v == null ? '—' : Number(v).toLocaleString('pt-PT', { style: 'currency', currency: 'EUR' });
}

let temporizador;
export function aviso(texto) {
  let t = $('#aviso-toast');
  if (!t) { t = document.createElement('div'); t.id = 'aviso-toast'; document.body.appendChild(t); }
  t.textContent = texto;
  t.classList.add('visivel');
  clearTimeout(temporizador);
  temporizador = setTimeout(() => t.classList.remove('visivel'), 3200);
}

export function estadoLigacao(ligado) {
  const el = $('.ligacao');
  if (!el) return;
  el.textContent = ligado ? 'ligado' : 'sem ligação';
  el.classList.toggle('off', !ligado);
}

// QR code: usa a biblioteca qrcode-generator, se carregou; senão mostra o texto.
export function qrSvg(texto) {
  if (window.qrcode) {
    const q = window.qrcode(0, 'M');
    q.addData(texto);
    q.make();
    return q.createSvgTag({ cellSize: 4, margin: 2, scalable: true });
  }
  return `<div class="caixa info" style="font-size:.7rem">${esc(texto)}</div>`;
}
