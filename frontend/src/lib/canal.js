// Ligação ao Gateway de eventos (DA6): WebSocket com reconexão automática.
// Os comandos saem por aqui; as respostas e notificações chegam por push.
// Tudo o que passa pelo canal fica registado na consola do navegador (DevTools).

const COR = { '→': 'color:#1d4f85;font-weight:600', '←': 'color:#276738;font-weight:600', '!': 'color:#a1261c;font-weight:600' };

export function registar(sentido, m) {
  const tipo = m.tipo || m.acao || '?';
  const id = m.idPedido ? ` · ${m.idPedido}` : '';
  console.groupCollapsed(`%c[park&ride] ${sentido} ${tipo}${id}`, COR[sentido] || '');
  console.log(m);
  console.groupEnd();
}

export class Canal {
  constructor({ aoReceber, aoMudarEstado, aoLigar }) {
    this.aoReceber = aoReceber;
    this.aoMudarEstado = aoMudarEstado || (() => {});
    this.aoLigar = aoLigar || (() => {});
    this.fila = [];
    this.fechado = false;
    this.ligar();
  }

  ligar() {
    const proto = location.protocol === 'https:' ? 'wss' : 'ws';
    this.ws = new WebSocket(`${proto}://${location.host}/ws`);
    this.ws.onopen = () => {
      console.info('[park&ride] ligado ao gateway');
      this.aoMudarEstado(true);
      this.aoLigar();
      this.fila.splice(0).forEach(m => this.ws.send(m));
    };
    this.ws.onclose = () => {
      this.aoMudarEstado(false);
      if (this.fechado) return;
      console.warn('[park&ride] ligação perdida; nova tentativa dentro de 1,5 s');
      this.temporizador = setTimeout(() => this.ligar(), 1500);
    };
    this.ws.onmessage = ev => {
      let m;
      try { m = JSON.parse(ev.data); } catch (e) { console.error('[park&ride] mensagem inválida', ev.data, e); return; }
      registar(m.tipo === 'erro' ? '!' : '←', m);
      try { this.aoReceber(m); } catch (e) { console.error('[park&ride] erro ao tratar', m.tipo, e); }
    };
  }

  enviar(acao, idPedido = null, dados = {}) {
    const msg = { acao, idPedido, dados };
    registar('→', msg);
    const texto = JSON.stringify(msg);
    if (this.ws.readyState === WebSocket.OPEN) this.ws.send(texto); else this.fila.push(texto);
  }

  fechar() {
    this.fechado = true;
    clearTimeout(this.temporizador);
    this.ws.close();
  }
}
