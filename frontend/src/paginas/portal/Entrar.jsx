import { useState } from 'react';

export default function Entrar({ aoEntrar }) {
  const [token, setToken] = useState('');
  return (
    <section className="cartao estreito">
      <h2>Entrar</h2>
      <p className="nota">Acesso reservado a técnicos municipais. Para a demonstração, use o token <code>municipio-demo</code>.</p>
      <form onSubmit={e => { e.preventDefault(); aoEntrar(token); }}>
        <label htmlFor="token">Token de acesso</label>
        <input id="token" name="token" type="password" autoComplete="current-password" value={token} onChange={e => setToken(e.target.value)} />
        <button className="bloco" style={{ marginTop: 14 }}>Entrar</button>
      </form>
    </section>
  );
}
