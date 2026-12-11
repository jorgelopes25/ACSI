import { useEffect, useRef, useState } from 'react';
import { useAviso } from '../../componentes/Avisos.jsx';

/** Lê um QR code com a câmara traseira (BarcodeDetector). Precisa de HTTPS ou localhost. */
export default function LeitorQR({ aoLer }) {
  const aviso = useAviso();
  const video = useRef(null);
  const [ativo, setAtivo] = useState(false);
  const stream = useRef(null);

  const parar = () => { stream.current?.getTracks().forEach(t => t.stop()); stream.current = null; setAtivo(false); };
  useEffect(() => parar, []); // desliga a câmara ao sair do ecrã

  async function ler() {
    if (!('BarcodeDetector' in window)) { aviso('Este navegador não lê QR codes; introduza o código.'); return; }
    try {
      stream.current = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment' } });
      setAtivo(true);
      const v = video.current;
      v.srcObject = stream.current;
      await v.play();
      const detetor = new window.BarcodeDetector({ formats: ['qr_code'] });
      const ciclo = async () => {
        if (!stream.current) return;
        const r = await detetor.detect(v).catch(() => []);
        if (r.length) { parar(); aoLer(r[0].rawValue); } else requestAnimationFrame(ciclo);
      };
      ciclo();
    } catch {
      parar();
      aviso('Sem acesso à câmara.');
    }
  }

  return (
    <>
      <video id="camara" ref={video} className={ativo ? '' : 'escondido'} playsInline muted />
      <div className="acoes">
        {ativo
          ? <button className="sec" onClick={parar}>Parar a câmara</button>
          : <button className="sec" onClick={ler}>Ler com a câmara</button>}
      </div>
    </>
  );
}
