import { useEffect, useReducer, useRef, useState } from 'react';
import { Navigate, Route, Routes, useLocation, useNavigate } from 'react-router-dom';
import Cabecalho from '../../componentes/Cabecalho.jsx';
import Navegacao from '../../componentes/Navegacao.jsx';
import { IconeBilhete, IconeLista, IconeNovo } from '../../componentes/Icones.jsx';
import { useAviso } from '../../componentes/Avisos.jsx';
import { useCanal } from '../../lib/useCanal.js';
import { useEcraLargo } from '../../lib/useEcraLargo.js';
import { AppContexto } from './contexto.js';
import { avisoDaMensagem, estadoInicial, guardar, pedidosReducer } from './estadoPedidos.js';
import ListaPedidos from './ListaPedidos.jsx';
import NovoPedido from './NovoPedido.jsx';
import VistaPedido from './VistaPedido.jsx';
import ConfirmarPresenca from './ConfirmarPresenca.jsx';
import MeusTitulos from './MeusTitulos.jsx';

/**
 * App do Requerente de Viagem / Viajante.
 * Telemóvel: um ecrã de cada vez, com a barra de navegação no fundo (Pedidos · Novo · Títulos).
 * A partir de 960 px: lista fixa à esquerda e conteúdo à direita; a barra do fundo desaparece.
 * Rotas: /  (lista; em ecrã largo, o formulário)   /novo   /pedido/:id   /titulos
 */
export default function PaginaApp() {
  const [estado, dispatch] = useReducer(pedidosReducer, undefined, estadoInicial);
  const [zonas, setZonas] = useState([]);
  const [presencaPara, setPresencaPara] = useState(null); // pedido à espera da autorização de localização
  const pendente = useRef(null); // dados do pedido à espera do idPedido (pedidoSubmetido)
  const atual = useRef(estado);
  atual.current = estado;

  const navegar = useNavigate();
  const aviso = useAviso();
  const largo = useEcraLargo();
  const { pathname } = useLocation();

  useEffect(() => guardar(estado), [estado]);

  function receber(m) {
    if (m.tipo === 'zonas') { setZonas(m.dados?.zonas || []); return; }
    if (m.tipo === 'pedidoSubmetido' && pendente.current) {
      const pedido = { idPedido: m.idPedido, ...pendente.current, estado: 'Submetido', criadoEm: new Date().toISOString(), compra: {} };
      pendente.current = null;
      dispatch({ tipo: 'novo', pedido });
      navegar(`/pedido/${m.idPedido}`);
      return;
    }
    if (!atual.current.pedidos[m.idPedido]) return;
    aviso(avisoDaMensagem(m));
    if (m.tipo === 'pedirLocalizacao') setPresencaPara(m.idPedido);
    if (m.tipo === 'presencaConfirmada') setPresencaPara(null);
    dispatch({ tipo: 'mensagem', m });
  }

  const { enviar, ligado } = useCanal(receber, () => {
    enviar('subscrever', null, { idsPedido: atual.current.ordem });
    enviar('listarZonas');
  });

  function submeter(dados, prosseguirForaZona = false) {
    const { destino, ocupantes, origem, horaChegadaPrevista } = dados;
    const destinoCoordenadas = dados.destinoCoordenadas || null;
    pendente.current = { destino, ocupantes, origem, horaChegadaPrevista, destinoCoordenadas };
    enviar('criarPedido', null, {
      destino, ocupantes, origem, horaChegadaPrevista, ...(destinoCoordenadas ? { destinoCoordenadas } : {}),
      idRequerente: estado.idRequerente, prosseguirForaZona,
    });
  }

  const naLista = pathname === '/';
  const contexto = { estado, dispatch, enviar, submeter, zonas };
  const nTitulos = estado.ordem.reduce((n, id) => n + (estado.pedidos[id]?.titulos?.length || 0), 0);
  const separadores = [
    { para: '/', rotulo: 'Pedidos', Icone: IconeLista, fim: true, ativo: naLista || pathname.startsWith('/pedido/') },
    { para: '/novo', rotulo: 'Novo pedido', Icone: IconeNovo },
    { para: '/titulos', rotulo: 'Títulos', Icone: IconeBilhete, contador: nTitulos },
  ];

  return (
    <AppContexto.Provider value={contexto}>
      <Cabecalho titulo="Park&Ride" subtitulo="Pentágono" ligado={ligado}
                 aoVoltar={!largo && pathname.startsWith('/pedido/') ? () => navegar('/') : undefined} />
      <main className="app com-nav">
        {(largo || naLista) && (
          <section className="lateral"><ListaPedidos /></section>
        )}
        {(largo || !naLista) && (
          <div className="conteudo">
            <Routes>
              <Route index element={<NovoPedido />} />
              <Route path="novo" element={<NovoPedido />} />
              <Route path="pedido/:id" element={<VistaPedido />} />
              <Route path="titulos" element={<MeusTitulos />} />
              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </div>
        )}
      </main>
      {!largo && <Navegacao itens={separadores} />}
      <ConfirmarPresenca idPedido={presencaPara} aoFechar={() => setPresencaPara(null)} />
    </AppContexto.Provider>
  );
}
