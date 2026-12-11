import { Polygon, Tooltip } from 'react-leaflet';

/**
 * Zonas de acesso restrito a azul.
 * Sem aoClicar, o toque atravessa a zona e chega ao mapa (na App serve para marcar o destino dentro dela).
 */
export default function CamadaZonas({ zonas, aoClicar }) {
  return (zonas || []).filter(z => z.limites?.length).map((z, i) => (
    <Polygon key={z.idZona || `${z.nome}-${i}`} positions={z.limites}
             pathOptions={{ color: '#1d4f85', weight: 2, fillOpacity: 0.12 }}
             bubblingMouseEvents={!aoClicar}
             eventHandlers={aoClicar ? { click: () => aoClicar(z) } : undefined}>
      <Tooltip sticky>{z.nome}{z.municipio ? ` · ${z.municipio}` : ''}</Tooltip>
    </Polygon>
  ));
}
