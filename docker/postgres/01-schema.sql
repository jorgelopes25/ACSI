-- Servidor de dados (Figura 23): um schema por componente.
-- {O1.1.d} é partido por idPedido (DA7); no protótipo, uma única instância PostgreSQL.

CREATE SCHEMA IF NOT EXISTS pedidos;
CREATE SCHEMA IF NOT EXISTS recomendacao;
CREATE SCHEMA IF NOT EXISTS compra;
CREATE SCHEMA IF NOT EXISTS municipal;

-- {O1.1.d} Pedidos
CREATE TABLE IF NOT EXISTS pedidos.pedidos (
  id_pedido           varchar(40) PRIMARY KEY,
  id_requerente       varchar(80),
  origem_lat          double precision,
  origem_lon          double precision,
  destino             text,
  destino_formatado   text,
  destino_lat         double precision,
  destino_lon         double precision,
  ocupantes           integer,
  hora_chegada        timestamptz,
  municipio           varchar(60),
  id_zona             varchar(40),
  estado              varchar(40) NOT NULL,
  id_proposta         varchar(80),
  opcao               integer,
  id_parque           varchar(40),
  nome_parque         text,
  carreira            varchar(40),
  paragem_embarque    varchar(40),
  presenca_confirmada boolean DEFAULT false,
  metodo_presenca     varchar(10),
  pagamento_confirmado boolean DEFAULT false,
  codigo_promocional  varchar(40),
  titulos             text,
  edicao_pendente     text,
  ultima_proposta     text,
  ultimo_erro         varchar(60),
  criado_em           timestamptz DEFAULT now(),
  atualizado_em       timestamptz DEFAULT now()
);
CREATE INDEX IF NOT EXISTS pedidos_zona_estado ON pedidos.pedidos (id_zona, estado);
CREATE INDEX IF NOT EXISTS pedidos_parque_estado ON pedidos.pedidos (id_parque, estado);

-- {O2.3.d} Propostas (data sink do pipeline)
CREATE TABLE IF NOT EXISTS recomendacao.propostas (
  id_proposta  varchar(80) PRIMARY KEY,
  id_pedido    varchar(40) NOT NULL,
  conteudo     text NOT NULL,
  valida_ate   timestamptz,
  estimada     boolean,
  alternativa  boolean,
  criada_em    timestamptz DEFAULT now()
);
CREATE INDEX IF NOT EXISTS propostas_pedido ON recomendacao.propostas (id_pedido);

-- Estado da saga de compra (P5)
CREATE TABLE IF NOT EXISTS compra.compras (
  id_pedido         varchar(40) PRIMARY KEY,
  estado            varchar(40) NOT NULL,
  n_titulos         integer,
  id_parque         varchar(40),
  carreira          varchar(40),
  paragem_embarque  varchar(40),
  metodo_presenca   varchar(10),
  codigo            varchar(40),
  desconto_percent  integer,
  preco_total       numeric(10,2),
  desconto          numeric(10,2),
  id_transacao      varchar(40),
  atualizado_em     timestamptz DEFAULT now()
);

-- {O3.3.d} Títulos de transporte (QR codes assinados, RNF09)
CREATE TABLE IF NOT EXISTS compra.titulos (
  id_titulo   varchar(40) PRIMARY KEY,
  id_pedido   varchar(40) NOT NULL,
  qr_code     text NOT NULL,
  emitido_em  timestamptz DEFAULT now()
);

-- {O4.2.d} Paragens e QR codes
CREATE TABLE IF NOT EXISTS compra.paragens (
  id_paragem  varchar(40) PRIMARY KEY,
  id_parque   varchar(40),
  nome        text,
  codigo_qr   varchar(80) UNIQUE NOT NULL
);
INSERT INTO compra.paragens (id_paragem, id_parque, nome, codigo_qr) VALUES
  ('PG-TAI-01', 'PK-TAI', 'Caldas das Taipas (Parque)', 'PPR-QR:PG-TAI-01'),
  ('PG-PNT-01', 'PK-PNT', 'Ponte (Parque)', 'PPR-QR:PG-PNT-01'),
  ('PG-SLV-02', 'PK-SLV', 'Silvares (Parque)', 'PPR-QR:PG-SLV-02'),
  ('PG-PEV-01', 'PK-PEV', 'Pevidém (Parque)', 'PPR-QR:PG-PEV-01'),
  ('PG-AZU-01', 'PK-AZU', 'Azurém (Parque)', 'PPR-QR:PG-AZU-01'),
  ('PG-BRG-EST', 'PK-BRG-EST', 'Estádio Municipal (Parque)', 'PPR-QR:PG-BRG-EST'),
  ('PG-TOU-01', NULL, 'Toural', 'PPR-QR:PG-TOU-01')
ON CONFLICT DO NOTHING;

-- {O5.1.d} Zonas de acesso restrito
CREATE TABLE IF NOT EXISTS municipal.zonas (
  id_zona       varchar(40) PRIMARY KEY,
  nome          text NOT NULL,
  municipio     varchar(60) NOT NULL,
  limites       text NOT NULL,
  inicio        timestamptz,
  fim           timestamptz,
  atualizado_em timestamptz DEFAULT now()
);
INSERT INTO municipal.zonas (id_zona, nome, municipio, limites, inicio) VALUES
  ('ZN-GMR-CH', 'Centro Histórico de Guimarães', 'Guimarães',
   '[[41.4490,-8.2995],[41.4490,-8.2875],[41.4400,-8.2875],[41.4400,-8.2995]]', '2026-01-01T00:00:00Z'),
  ('ZN-BRG-CH', 'Centro Histórico de Braga', 'Braga',
   '[[41.5535,-8.4315],[41.5535,-8.4195],[41.5465,-8.4195],[41.5465,-8.4315]]', '2026-01-01T00:00:00Z')
ON CONFLICT DO NOTHING;

-- {O6.1.d} Eventos
CREATE TABLE IF NOT EXISTS municipal.eventos (
  id_evento     varchar(40) PRIMARY KEY,
  nome          text NOT NULL,
  parques       text NOT NULL,
  inicio        timestamptz NOT NULL,
  fim           timestamptz NOT NULL,
  efeito        varchar(10) NOT NULL,
  atualizado_em timestamptz DEFAULT now()
);
INSERT INTO municipal.eventos (id_evento, nome, parques, inicio, fim, efeito) VALUES
  ('EV-2026-0457', 'Festas Gualterianas', '["PK-SLV"]', '2027-08-06T08:00:00Z', '2027-08-09T23:59:00Z', 'bloquear')
ON CONFLICT DO NOTHING;
