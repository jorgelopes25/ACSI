import Qr from '../../componentes/Qr.jsx';

/** Títulos de transporte emitidos: um QR code por ocupante. */
export default function Titulos({ titulos }) {
  return (
    <div className="cartao">
      <h2>Títulos de transporte</h2>
      <p className="nota">Ficam guardados neste dispositivo e podem ser mostrados sem rede.</p>
      <div className="titulos">
        {titulos.map((t, i) => <Qr key={t.idTitulo} valor={t.qrCode} titulo={`Ocupante ${i + 1}`} codigo={t.idTitulo} />)}
      </div>
    </div>
  );
}
