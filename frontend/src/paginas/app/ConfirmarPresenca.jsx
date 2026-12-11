import Modal from '../../componentes/Modal.jsx';
import { obterGps } from '../../lib/gps.js';
import { useApp } from './contexto.js';

/** UC4.1: o servidor pediu a localização para confirmar que o utilizador está no parque escolhido. */
export default function ConfirmarPresenca({ idPedido, aoFechar }) {
  const { estado, enviar } = useApp();
  const p = idPedido ? estado.pedidos[idPedido] : null;
  const parque = p?.aceite?.parque?.posicaoParque;

  const responder = dados => { enviar('localizacao', idPedido, dados); aoFechar(); };
  const usarGps = async () => {
    const g = await obterGps().catch(() => null);
    responder(g ? { disponivel: true, consentimento: true, ...g } : { disponivel: false, consentimento: true });
  };

  return (
    <Modal aberto={!!p} titulo="Confirmar presença no parque" aoFechar={() => responder({ disponivel: false, consentimento: false })}>
      <p>Para libertar o código promocional, precisamos de confirmar que está no parque escolhido.
        A localização é usada só agora e não fica guardada.</p>
      <div className="acoes">
        <button onClick={usarGps}>Usar a localização deste dispositivo</button>
        {parque && (
          <>
            <button className="sec" onClick={() => responder({ disponivel: true, consentimento: true, lat: parque.lat + 0.0002, lon: parque.lon + 0.0002, precisaoM: 12 })}>
              Demonstração: estou no parque
            </button>
            <button className="sec" onClick={() => responder({ disponivel: true, consentimento: true, lat: parque.lat + 0.018, lon: parque.lon, precisaoM: 15 })}>
              Demonstração: estou a 2 km do parque
            </button>
          </>
        )}
        <button className="perigo" onClick={() => responder({ disponivel: false, consentimento: false })}>Não autorizar</button>
      </div>
    </Modal>
  );
}
