// Dados fixos usados pelos ecrãs. Para acrescentar destinos rápidos ou origens, basta editar estas listas.

export const DESTINOS_RAPIDOS = [
  'Largo da Oliveira, Guimarães', 'Castelo de Guimarães', 'Paço dos Duques, Guimarães',
  'Sé de Braga', 'Universidade do Minho Azurém, Guimarães', 'Rua de Santo António',
];

/** Origens de demonstração; "gps" usa a localização do dispositivo. */
export const ORIGENS = [
  { valor: 'gps', nome: 'A minha localização (GPS)' },
  { valor: '41.4836,-8.3496', nome: 'Caldas das Taipas, Guimarães' },
  { valor: '41.4080,-8.5190', nome: 'Vila Nova de Famalicão (centro)' },
  { valor: '41.5610,-8.3970', nome: 'Gualtar, Braga' },
  { valor: '41.5320,-8.6190', nome: 'Barcelos (centro)' },
  { valor: '41.1579,-8.6291', nome: 'Porto (fora do Pentágono)' },
];
export const ORIGEM_POR_OMISSAO = '41.4836,-8.3496';

export const PARAGENS = {
  'PG-TAI-01': 'Caldas das Taipas', 'PG-PNT-01': 'Ponte (Parque)', 'PG-SLV-02': 'Silvares (Parque)',
  'PG-PEV-01': 'Pevidém (Parque)', 'PG-AZU-01': 'Azurém (Parque)', 'PG-MUR-01': 'Mumadona',
  'PG-TOU-01': 'Toural', 'PG-BRG-EST': 'Estádio Municipal (Parque)', 'PG-BRG-AV': 'Avenida Central',
};
export const nomeParagem = id => PARAGENS[id] || id;

/** Paragens com QR code afixado (painel de demonstração). */
export const PARAGENS_COM_QR = {
  'PG-PNT-01': 'Ponte (Parque)', 'PG-SLV-02': 'Silvares (Parque)', 'PG-PEV-01': 'Pevidém (Parque)',
  'PG-AZU-01': 'Azurém (Parque)', 'PG-TAI-01': 'Caldas das Taipas (Parque)', 'PG-BRG-EST': 'Estádio Municipal (Parque)',
  'PG-TOU-01': 'Toural',
};

export const MUNICIPIOS = ['Guimarães', 'Braga', 'Barcelos', 'Vila Nova de Famalicão', 'Viana do Castelo'];

export const MEIOS_PAGAMENTO = [
  { valor: 'MBWAY', nome: 'MB WAY' },
  { valor: 'CARTAO', nome: 'Cartão bancário' },
  { valor: 'APPLE_PAY', nome: 'Apple Pay' },
];
