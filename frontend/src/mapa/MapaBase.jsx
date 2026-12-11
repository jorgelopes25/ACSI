import { useEffect } from 'react';
import { MapContainer, TileLayer, useMap } from 'react-leaflet';
import 'leaflet/dist/leaflet.css';

export const CENTRO_PENTAGONO = [41.50, -8.45];

/** Recalcula o tamanho do mapa quando o contentor muda (p. ex. ao abrir um painel ou rodar o telemóvel). */
function AjustarTamanho() {
  const mapa = useMap();
  useEffect(() => {
    const obs = new ResizeObserver(() => mapa.invalidateSize());
    obs.observe(mapa.getContainer());
    return () => obs.disconnect();
  }, [mapa]);
  return null;
}

/** Mapa do OpenStreetMap com o tamanho e o estilo da classe .mapa. Os filhos são camadas do react-leaflet. */
export default function MapaBase({ centro = CENTRO_PENTAGONO, zoom = 10, rotulo, children }) {
  return (
    <div className="mapa" role="application" aria-label={rotulo}>
      <MapContainer center={centro} zoom={zoom} style={{ height: '100%', width: '100%', borderRadius: 'inherit' }}>
        <TileLayer url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png" maxZoom={19}
                   attribution="© colaboradores do OpenStreetMap" />
        <AjustarTamanho />
        {children}
      </MapContainer>
    </div>
  );
}

const arred = v => Math.round(v * 1e5) / 1e5;
/** LatLng do Leaflet → { lat, lon } com 5 casas decimais (~1 m). */
export const ponto = ll => ({ lat: arred(ll.lat), lon: arred(ll.lng) });
/** LatLng do Leaflet → [lat, lon] com 5 casas decimais. */
export const par = ll => [arred(ll.lat), arred(ll.lng)];
