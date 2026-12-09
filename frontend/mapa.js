// Mapas da App e do Portal (Leaflet + OpenStreetMap). Se a biblioteca não carregou (sem rede),
// mapaDisponivel() devolve false e as páginas continuam a funcionar só com texto.
const CENTRO = [41.50, -8.45]; // Pentágono Urbano do Minho
const L = () => window.L;

export const mapaDisponivel = () => !!window.L;

export function criarMapa(el, { centro = CENTRO, zoom = 10 } = {}) {
  const mapa = L().map(el, { zoomControl: true, tap: true }).setView(centro, zoom);
  L().tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 19, attribution: '© colaboradores do OpenStreetMap',
  }).addTo(mapa);
  // o mapa pode ser criado dentro de um bloco escondido: recalcula o tamanho quando fica visível
  new ResizeObserver(() => mapa.invalidateSize()).observe(el);
  return mapa;
}

const pino = () => L().divIcon({ className: 'pino', html: '<span></span>', iconSize: [28, 28], iconAnchor: [14, 28] });
const vertice = () => L().divIcon({ className: 'vertice', iconSize: [16, 16], iconAnchor: [8, 8] });

/** Zonas de acesso restrito, desenhadas por baixo do resto. Devolve a camada (para limpar depois). */
export function desenharZonas(mapa, zonas, { aoClicar, camada } = {}) {
  const c = camada || L().layerGroup().addTo(mapa);
  c.clearLayers();
  for (const z of zonas || []) {
    if (!z.limites?.length) continue;
    // na App o toque numa zona tem de chegar ao mapa (marca o destino); no Portal abre a zona para edição
    const pol = L().polygon(z.limites, { color: '#1d4f85', weight: 2, fillOpacity: .12, bubblingMouseEvents: !aoClicar }).addTo(c);
    pol.bindTooltip(`${z.nome}${z.municipio ? ' · ' + z.municipio : ''}`, { sticky: true });
    if (aoClicar) pol.on('click', () => aoClicar(z));
  }
  return c;
}

/**
 * Escolha de um ponto (destino do pedido). Tocar no mapa coloca o pino; o pino pode ser arrastado.
 * aoMudar recebe {lat, lon} ou null.
 */
export function seletorPonto(el, aoMudar) {
  const mapa = criarMapa(el);
  const camadaZonas = L().layerGroup().addTo(mapa);
  let marcador = null;
  const definir = (ll, avisar = true) => {
    if (!ll) { if (marcador) mapa.removeLayer(marcador); marcador = null; if (avisar) aoMudar(null); return; }
    if (!marcador) {
      marcador = L().marker(ll, { icon: pino(), draggable: true, autoPan: true }).addTo(mapa);
      marcador.on('dragend', () => aoMudar(arredondar(marcador.getLatLng())));
    } else marcador.setLatLng(ll);
    if (avisar) aoMudar(arredondar(marcador.getLatLng()));
  };
  mapa.on('click', ev => definir(ev.latlng));
  return {
    mapa,
    definir: p => { definir(p ? [p.lat, p.lon] : null, false); if (p) mapa.setView([p.lat, p.lon], Math.max(mapa.getZoom(), 14)); },
    zonas: lista => desenharZonas(mapa, lista, { camada: camadaZonas }),
  };
}

/**
 * Desenho de um polígono (zona de acesso restrito). Cada toque acrescenta um vértice;
 * os vértices podem ser arrastados. aoMudar recebe a lista de [lat, lon].
 */
export function desenhoPoligono(el, aoMudar) {
  const mapa = criarMapa(el);
  const camadaZonas = L().layerGroup().addTo(mapa);
  const camada = L().layerGroup().addTo(mapa);
  let pontos = [];

  const redesenhar = (avisar = true) => {
    camada.clearLayers();
    if (pontos.length >= 2) {
      L().polygon(pontos, { color: '#b07d00', weight: 3, dashArray: pontos.length < 3 ? '6 6' : null, fillColor: '#f3b62b', fillOpacity: .25, interactive: false }).addTo(camada);
    }
    pontos.forEach((p, i) => {
      const m = L().marker(p, { icon: vertice(), draggable: true, title: `Vértice ${i + 1}` }).addTo(camada);
      m.on('drag', () => { pontos[i] = arredondarPar(m.getLatLng()); redesenharLinha(); });
      m.on('dragend', () => redesenhar());
    });
    if (avisar) aoMudar(pontos.slice());
  };
  // durante o arrasto só se atualiza o polígono, para não recriar o marcador que está a ser arrastado
  const redesenharLinha = () => camada.eachLayer(l => { if (l instanceof L().Polygon) l.setLatLngs(pontos); });

  mapa.on('click', ev => { pontos.push(arredondarPar(ev.latlng)); redesenhar(); });

  return {
    mapa,
    definir(lista, enquadrar = true) {
      pontos = (lista || []).filter(p => Array.isArray(p) && p.length === 2).map(p => [Number(p[0]), Number(p[1])]);
      redesenhar(false);
      if (enquadrar && pontos.length) mapa.fitBounds(pontos, { padding: [30, 30], maxZoom: 16 });
    },
    desfazer() { pontos.pop(); redesenhar(); },
    limpar() { pontos = []; redesenhar(); },
    zonas: (lista, aoClicar) => desenharZonas(mapa, lista, { aoClicar, camada: camadaZonas }),
  };
}

const r5 = v => Math.round(v * 1e5) / 1e5;
const arredondar = ll => ({ lat: r5(ll.lat), lon: r5(ll.lng) });
const arredondarPar = ll => [r5(ll.lat), r5(ll.lng)];
