import { QRCodeSVG } from 'qrcode.react';

/** QR code com legenda (títulos de transporte e QR codes das paragens). */
export default function Qr({ valor, titulo, codigo }) {
  return (
    <div className="titulo">
      <QRCodeSVG value={valor} level="M" marginSize={2} title={titulo} />
      <b>{titulo}</b>
      <code>{codigo ?? valor}</code>
    </div>
  );
}
