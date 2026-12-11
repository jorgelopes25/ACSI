import { useEffect, useMemo } from 'react';
import L from 'leaflet';
import { Marker, useMap, useMapEvents } from 'react-leaflet';
import MapaBase, { ponto } from './MapaBase.jsx';
import CamadaZonas from './CamadaZonas.jsx';

const iconePino = L.divIcon({ className: 'pino', html: '<span></span>', iconSize: [28, 28], iconAnchor: [14, 28] });

function Cliques({ aoMudar }) {
  useMapEvents({ click: ev => aoMudar(ponto(ev.latlng)) });
  return null;
}

/** Centra o mapa no ponto quando ele chega de fora (p. ex. ao editar um pedido que já tinha destino no mapa). */
function Centrar({ valor }) {
  const mapa = useMap();
  useEffect(() => {
    if (valor && !mapa.getBounds().contains([valor.lat, valor.lon])) mapa.setView([valor.lat, valor.lon], 14);
  }, [valor, mapa]);
  return null;
}

/**
 * Escolha de um ponto (destino do pedido): tocar no mapa põe o pino; o pino pode ser arrastado.
 * valor: { lat, lon } ou null. aoMudar recebe o novo ponto.
 */
export default function SeletorPonto({ valor, aoMudar, zonas, rotulo = 'Mapa para marcar o destino' }) {
  const eventos = useMemo(() => ({ dragend: ev => aoMudar(ponto(ev.target.getLatLng())) }), [aoMudar]);
  return (
    <MapaBase rotulo={rotulo} centro={valor ? [valor.lat, valor.lon] : undefined} zoom={valor ? 14 : 10}>
      <CamadaZonas zonas={zonas} />
      <Cliques aoMudar={aoMudar} />
      <Centrar valor={valor} />
      {valor && <Marker position={[valor.lat, valor.lon]} icon={iconePino} draggable autoPan eventHandlers={eventos} />}
    </MapaBase>
  );
}
