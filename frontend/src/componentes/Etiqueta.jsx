// Etiqueta colorida com o estado de um pedido (ou outro texto curto).
const COR_POR_ESTADO = {
  'Concluído': 'ok', 'Aceite': 'azul', 'Sem proposta': 'erro', 'Cancelado': 'erro', 'Compra anulada': 'erro',
};

export default function Etiqueta({ children, cor }) {
  const classe = cor ?? COR_POR_ESTADO[children] ?? 'aviso';
  return <span className={`etiqueta ${classe}`}>{children}</span>;
}
