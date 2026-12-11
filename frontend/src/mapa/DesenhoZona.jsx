import { useEffect } from 'react';
import L from 'leaflet';
import { Marker, Polygon, Polyline, useMap, useMapEvents } from 'react-leaflet';
import MapaBase, { par } from './MapaBase.jsx';
import CamadaZonas from './CamadaZonas.jsx';

const iconeVertice = L.divIcon({ className: 'vertice', iconSize: [16, 16], iconAnchor: [8, 8] });
const ESTILO = { color: '#b07d00', weight: 3, fillColor: '#f3b62b', fillOpacity: 0.25 };

function Cliques({ aoAcrescentar }) {
  useMapEvents({ click: ev => aoAcrescentar(par(ev.latlng)) });
  return null;
}

/** Enquadra o mapa sempre que `chave` muda (zona aberta para edição, ou formulário limpo). */
function Enquadrar({ chave, pontos }) {
  const mapa = useMap();
  useEffect(() => {
    if (pontos.length) mapa.fitBounds(pontos, { padding: [30, 30], maxZoom: 16 });
  }, [chave]); // eslint-disable-line react-hooks/exhaustive-deps
  return null;
}

/**
 * Desenho de uma zona: cada toque acrescenta um canto; os cantos podem ser arrastados.
 * pontos: lista de [lat, lon]. aoMudar recebe a nova lista.
 * zonas: as outras zonas, a azul; aoEscolherZona é chamado ao tocar numa delas.
 * enquadrar: muda de valor quando o mapa deve enquadrar `enquadrarEm`.
 */
export default function DesenhoZona({ pontos, aoMudar, zonas, aoEscolherZona, enquadrar, enquadrarEm }) {
  const mover = (i, ll) => aoMudar(pontos.map((p, k) => (k === i ? par(ll) : p)));
  return (
    <MapaBase rotulo="Mapa para desenhar a zona">
      <CamadaZonas zonas={zonas} aoClicar={aoEscolherZona} />
      <Cliques aoAcrescentar={p => aoMudar([...pontos, p])} />
      <Enquadrar chave={enquadrar} pontos={enquadrarEm || pontos} />
      {pontos.length >= 3 && <Polygon positions={pontos} pathOptions={ESTILO} interactive={false} />}
      {pontos.length === 2 && <Polyline positions={pontos} pathOptions={{ ...ESTILO, dashArray: '6 6' }} interactive={false} />}
      {pontos.map((p, i) => (
        <Marker key={i} position={p} icon={iconeVertice} draggable title={`Canto ${i + 1}`}
                eventHandlers={{ dragend: ev => mover(i, ev.target.getLatLng()) }} />
      ))}
    </MapaBase>
  );
}
