/** Posição atual do dispositivo (pede consentimento ao utilizador). Rejeita se não houver GPS ou se for recusado. */
export function obterGps() {
  return new Promise((ok, falha) => {
    if (!navigator.geolocation) return falha(new Error('sem geolocalização'));
    navigator.geolocation.getCurrentPosition(
      p => ok({ lat: p.coords.latitude, lon: p.coords.longitude, precisaoM: Math.round(p.coords.accuracy) }),
      falha, { enableHighAccuracy: true, timeout: 8000 });
  });
}
