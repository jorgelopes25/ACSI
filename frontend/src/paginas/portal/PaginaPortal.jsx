import { useEffect, useRef, useState } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router-dom';
import Cabecalho from '../../componentes/Cabecalho.jsx';
import Navegacao from '../../componentes/Navegacao.jsx';
import { IconeEvento, IconePainel, IconeResumo, IconeSair, IconeZona } from '../../componentes/Icones.jsx';
import Girar from '../../componentes/Girar.jsx';
import { useAviso } from '../../componentes/Avisos.jsx';
import { useCanal } from '../../lib/useCanal.js';
import Entrar from './Entrar.jsx';
import Zonas from './Zonas.jsx';
import Eventos from './Eventos.jsx';
import Resumo from './Resumo.jsx';

const CHAVE_TOKEN = 'parkride.token';

/**
 * Portal Municipal: zonas de acesso restrito (UC5) e eventos (UC6). Só com perfil municipal (RNF13).
 * Rotas: /portal (resumo)   /portal/zonas   /portal/eventos
 * Barra lateral a partir de 960 px; no telemóvel, a mesma navegação fica no fundo do ecrã.
 */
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
  const { pathname } = useLocation();

  // ao mudar de secção, a mensagem da última operação deixa de fazer sentido
  useEffect(() => setResultado(null), [pathname]);

  function receber(m) {
    const d = m.dados || {};
    if (m.tipo === 'entradaMunicipal') {
      if (!d.ok) { aviso('Token inválido.'); sessionStorage.removeItem(CHAVE_TOKEN); setAutenticado(false); return; }
      sessionStorage.setItem(CHAVE_TOKEN, tokenAtual.current);
      setAutenticado(true);
      setResultado(null);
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

  function sair() {
    enviar('sairMunicipal'); // o Gateway retira o perfil municipal a esta ligação
    sessionStorage.removeItem(CHAVE_TOKEN);
    setToken('');
    setAutenticado(false);
  }

  /** Envia um comando municipal e mostra "A gravar…" até chegar a resposta. */
  function executar(acao, d) {
    ultimo.current = { acao, dados: d };
    enviar(acao, null, d);
    setResultado({ aGravar: true });
  }

  const agora = Date.now();
  const aDecorrer = dados.eventos.filter(e => new Date(e.inicio) <= agora && new Date(e.fim) >= agora).length;
  const secoes = [
    { para: '/portal', rotulo: 'Resumo', Icone: IconeResumo, fim: true },
    { para: '/portal/zonas', rotulo: 'Zonas', Icone: IconeZona, contador: dados.zonas.length },
    { para: '/portal/eventos', rotulo: 'Eventos', Icone: IconeEvento, contador: aDecorrer },
    { para: '/demo', rotulo: 'Demonstração', Icone: IconePainel, soLargo: true },
  ];
  const props = { executar, gravacoes };

  return (
    <>
      <Cabecalho titulo="Portal Municipal" subtitulo="Pentágono Park&Ride" inicio="/portal" ligado={ligado} />
      {!autenticado ? (
        <main className="largo"><Entrar aoEntrar={entrar} /></main>
      ) : (
        <div className="com-lateral">
          <Navegacao variante="lateral" titulo="Gestão municipal" rotulo="Secções do Portal" itens={secoes}
                     extra={<button type="button" className="nav-item nav-sair" onClick={sair}><IconeSair /><span>Sair</span></button>} />
          <main className="largo com-nav">
            {resultado?.aGravar && <div className="caixa info"><Girar />&ensp;A gravar…</div>}
            {resultado && !resultado.aGravar && <div className={`caixa ${resultado.ok ? 'ok' : 'erro'}`}>{resultado.mensagem}</div>}
            <Routes>
              <Route index element={<Resumo {...dados} />} />
              <Route path="zonas" element={<Zonas zonas={dados.zonas} {...props} />} />
              <Route path="eventos" element={<Eventos eventos={dados.eventos} parques={dados.parques} {...props} />} />
              <Route path="*" element={<Navigate to="/portal" replace />} />
            </Routes>
          </main>
        </div>
      )}
    </>
  );
}
