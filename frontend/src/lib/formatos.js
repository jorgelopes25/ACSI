// Formatação de valores para o ecrã (pt-PT).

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

export const ocupantesTxt = n => (n === 1 ? '1 ocupante' : `${n} ocupantes`);

/** "HH:MM" do campo de hora → ISO; se a hora já passou (mais de 5 min), assume o dia seguinte. */
export function chegadaIso(hhmm) {
  if (!hhmm) return null;
  const [h, m] = hhmm.split(':').map(Number);
  const d = new Date();
  d.setHours(h, m, 0, 0);
  if (d < new Date(Date.now() - 5 * 60000)) d.setDate(d.getDate() + 1);
  return d.toISOString();
}

/** Hora atual + minutos, no formato "HH:MM" do campo de hora. */
export const horaDaquiA = minutos => new Date(Date.now() + minutos * 60000).toTimeString().slice(0, 5);

/** ISO → valor do campo datetime-local (hora local). */
export function paraDataLocal(iso) {
  const d = new Date(iso);
  d.setMinutes(d.getMinutes() - d.getTimezoneOffset());
  return d.toISOString().slice(0, 16);
}

export const rotuloPonto = p => `Ponto no mapa (${p.lat.toFixed(5)}, ${p.lon.toFixed(5)})`;
export const ehRotuloPonto = t => /^Ponto no mapa \(/.test(t || '');
