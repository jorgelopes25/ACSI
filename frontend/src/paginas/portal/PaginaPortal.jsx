import { useRef, useState } from 'react';
import Cabecalho from '../../componentes/Cabecalho.jsx';
import Girar from '../../componentes/Girar.jsx';
import { useAviso } from '../../componentes/Avisos.jsx';
import { useCanal } from '../../lib/useCanal.js';
import Entrar from './Entrar.jsx';
import Zonas from './Zonas.jsx';
import Eventos from './Eventos.jsx';

const CHAVE_TOKEN = 'parkride.token';

/** Portal Municipal: zonas de acesso restrito (UC5) e eventos (UC6). Só com perfil municipal (RNF13). */
export default function PaginaPortal() {
  const aviso = useAviso();
  const [token, setToken] = useState(() => sessionStorage.getItem(CHAVE_TOKEN) || '');
  const [autenticado, setAutenticado] = useState(false);
  const [dados, setDados] = useState({ zonas: [], eventos: [], parques: [] });
  const [resultado, setResultado] = useState(null); // { ok, mensagem } | { aGravar: true }
  const [gravacoes, setGravacoes] = useState(0); // conta operações bem-sucedidas, para os formulários se limparem
  const ultimo = useRef(null);
  const tokenAtual = useRef(token);
  tokenAtual.current = token;

  function receber(m) {
    const d = m.dados || {};
    if (m.tipo === 'entradaMunicipal') {
      if (!d.ok) { aviso('Token inválido.'); sessionStorage.removeItem(CHAVE_TOKEN); setAutenticado(false); return; }
      sessionStorage.setItem(CHAVE_TOKEN, tokenAtual.current);
      setAutenticado(true);
      enviar('listarMunicipal', null, {});
    } else if (m.tipo === 'estadoMunicipal') {
      setDados({ zonas: d.zonas || [], eventos: d.eventos || [], parques: d.parques || [] });
    } else if (m.tipo === 'operacaoMunicipal') {
      // p. ex. eliminar uma zona com pedidos ativos: o servidor pede confirmação
      if (!d.ok && d.pedeConfirmacao && ultimo.current && confirm(d.mensagem)) {
        executar(ultimo.current.acao, { ...ultimo.current.dados, confirmar: true });
        return;
      }
      setResultado({ ok: d.ok, mensagem: d.mensagem });
      if (d.ok) setGravacoes(n => n + 1);
    }
  }

  const { enviar, ligado } = useCanal(receber, () => {
    if (tokenAtual.current) enviar('entrarMunicipal', null, { token: tokenAtual.current });
  });

  function entrar(t) {
    setToken(t);
    tokenAtual.current = t;
    enviar('entrarMunicipal', null, { token: t });
  }

  /** Envia um comando municipal e mostra "A gravar…" até chegar a resposta. */
  function executar(acao, d) {
    ultimo.current = { acao, dados: d };
    enviar(acao, null, d);
    setResultado({ aGravar: true });
  }

  return (
    <>
      <Cabecalho titulo="Portal Municipal" subtitulo="Pentágono Park&Ride" inicio="/portal" ligado={ligado} />
      <main className="largo">
        {!autenticado ? (
          <Entrar aoEntrar={entrar} />
        ) : (
          <>
            {resultado?.aGravar && <div className="caixa info"><Girar />&ensp;A gravar…</div>}
            {resultado && !resultado.aGravar && <div className={`caixa ${resultado.ok ? 'ok' : 'erro'}`}>{resultado.mensagem}</div>}
            <div className="grelha2">
              <Zonas zonas={dados.zonas} executar={executar} gravacoes={gravacoes} />
              <Eventos eventos={dados.eventos} parques={dados.parques} executar={executar} gravacoes={gravacoes} />
            </div>
          </>
        )}
      </main>
    </>
  );
}
