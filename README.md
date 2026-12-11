# Pentágono Park&Ride – protótipo M3

Implementação da arquitetura do relatório M2 (ACSI 2026/27): os três cenários críticos (C1, C2 e C3), com
Apache Kafka (canais e pipes), Kafka Streams (filters) e Apache Camel (conectores), tal como definido na DA8.

## Arrancar

Requisitos: Docker (com ~6 GB de memória disponível) e, para os testes ponta a ponta, Node 22+.

```bash
docker compose up -d --build        # compila com Maven dentro do Docker e corre os testes unitários
node testes-e2e/cenarios.mjs        # cenários C1, C3 e fluxos alternativos (~1 min, com a latência simulada)
node testes-e2e/cenarios.mjs --tudo # + C2 (MAP em baixo), F7 e UC6.5 (~2 min)
docker compose down -v              # parar e apagar dados
```

| Endereço | O quê |
|---|---|
| http://localhost:8000 | App PWA do Requerente de Viagem / Viajante |
| http://localhost:8000/portal | Portal Municipal (token `municipio-demo`, RNF13) |
| http://localhost:8000/demo | Painel de demonstração: liga falhas nos simuladores, QR codes das paragens |
| http://localhost:8086 | Kafka UI (mensagens em cada tópico) |
| localhost:19094 / localhost:15432 | Kafka e PostgreSQL, para correr um serviço fora do Docker |

Réplicas configuráveis em `.env` (`REPLICAS_PIPELINE`, `REPLICAS_GATEWAY`, …).

## Frontend (React)

O frontend é uma aplicação React 19 em JavaScript, compilada com Vite. O Docker compila-o sozinho
(`docker/frontend.Dockerfile`); para o editar com recarregamento imediato, deixe a stack a correr e:

```bash
cd frontend
npm install        # só da primeira vez
npm run dev        # http://localhost:5173 — /ws e /sim são reencaminhados para a stack (porta 8000)
```

```
frontend/src/
├── main.jsx                  rotas: /  (App)   /portal/*   /demo
├── estilos/base.css          estilos de tudo; cores e medidas nas variáveis de :root
├── lib/                      canal WebSocket (+ registo na consola), hooks, formatos, dados fixos, GPS
├── componentes/              peças partilhadas: Cabecalho, Navegacao (barra do fundo / lateral), Avisos, Etiqueta, Modal, Qr, Icones
├── mapa/                     mapas Leaflet: SeletorPonto (destino), DesenhoZona (zona), CamadaZonas
└── paginas/
    ├── app/                  App do visitante
    │   ├── estadoPedidos.js  o que a App faz com cada mensagem do Gateway (reducer)
    │   ├── PaginaApp.jsx     layout, barra do fundo (telemóvel), ligação ao Gateway, rotas /novo, /pedido/:id, /titulos
    │   └── NovoPedido, VistaPedido, Proposta, Opcao, PedidoAceite, Compra, LeitorQR, Titulos, MeusTitulos, ConfirmarPresenca
    ├── portal/               Portal Municipal: barra lateral; Entrar, Resumo (/portal), Zonas (/portal/zonas), Eventos (/portal/eventos)
    └── demo/                 painel de demonstração
```

## Estrutura (vista de desenvolvimento, Figura 19)

| Módulo | Componente | Objetos 4SRS | Tecnologia |
|---|---|---|---|
| `contratos` | Contratos de mensagens | esquemas dos 20 tópicos (Tabela 47) | Jackson |
| `cliente-googlemaps` | biblioteca cliente do Conector Google Maps | usada pelo F2 e pelo F5 (DA4, DA11) | `java.net.http` |
| `gateway` | Gateway de eventos (DA6) | — | Spring WebSocket + Spring Kafka |
| `servico-pedidos` | Serviço de Pedidos (P3) | F1 {O1.1.c}, F2 {O1.4.c}, {O1.2.c}, {O1.3.c}, {O1.1.d} | Kafka Streams |
| `servico-recomendacao` | Pipeline de Recomendação (P4) | F3 {O2.1.c}, F4 {O2.2.c}, F6 {O2.3.c}, F7 {O2.4.c}, sink {O2.3.d}, {O2.4.d} | Kafka Streams |
| `servico-integracao` | Servidor de Integração (P2) | Conector MAP {O2.1.i}, F5 {O2.3.i}, Conector Bilhética {O3.3.i} | Apache Camel |
| `servico-compra` | Serviço de Compra e Presença (P5) | {O3.1.c}–{O3.4.c}, {O3.3.d}, {O4.1.c}, {O4.2.c}, {O4.2.d} | Spring Kafka (saga) |
| `servico-gestao-municipal` | Gestão Municipal e Notificações (P6) | {O5.1.c}–{O5.4.c}, {O6.1.c}–{O6.5.c}, {O5.1.d}, {O6.1.d} | Spring Kafka |
| `simuladores` | nós externos: MAP, API Google Maps, Sistema de Compra de Bilhetes | — | Spring Web |
| `frontend` | App PWA ({O1.1.i}, {O1.4.i}, {O3.1.i}, {O4.2.i}, {O6.5.i}) e Portal Municipal ({O5.1.i}) | — | React + Vite, nginx |
| `docker` | Canal de mensagens (Kafka, 20 tópicos) e Servidor de dados (PostgreSQL) | — | — |

O pipeline F1 → F7 atravessa três servidores só por tópicos:
`pedido` → F1 → `pedido-validado` → F2 → `pedido-geocodificado` → F3 → `parques-candidatos` → F4 →
`combinacoes` → F5 → `combinacoes-com-tempos` → F6 → `propostas` | `sem-proposta` → F7 → `propostas` | `erro`.
As tabelas `ocupacao`, `horarios`, `zonas` e `bloqueios` são tópicos compactados que cada réplica
materializa localmente (DA3, DA9).

## Guião de demonstração

**C1 (nominal).** Na App: «Novo pedido» → «Largo da Oliveira, Guimarães» → «Pedir proposta» → «Aceitar».
Recebe «pedido recebido» e, por push, a proposta, normalmente em 3 a 4,5 s.

**Tempo de resposta dos sistemas externos.** Os simuladores (MAP, API Google Maps e bilhética) esperam entre
1 e 2 s em cada pedido, como um servidor real. O intervalo muda-se no painel de demonstração, ou no arranque
com `SIM_LATENCIA_MIN_MS` e `SIM_LATENCIA_MAX_MS` (0 e 0 desliga). Para caber nesse tempo, o tempo máximo da
API Google Maps passou de 2000 para 2500 ms, e o F5 pede as duas matrizes de tempos (carro e a pé) em paralelo.

**C2 (MAP indisponível).** No painel de demonstração, ligue `mapIndisponivel` e espere ~70 s. Um novo pedido recebe
a proposta em ≤ 5 s, marcada **estimada** (a última leitura tem mais de 60 s). Desligue a falha para recuperar.

**C3 (compra com emissão parcial anulada).** Com um pedido aceite, ligue `emissaoParcial`. Na App: «Cheguei ao parque» →
«estou no parque» → «Confirmar compra». A compra é anulada e reembolsada. Desligue e repita para ver os 3 títulos com
QR code. «Estou a 2 km» obriga a ler o QR code da paragem (UC4.2).

Outros: `respostaPagamentoPerdida` (RNF08: o conector repete com a mesma chave e o painel mostra 1 cobrança),
`parquesProximosCheios` (F7 propõe o parque das Taipas, no raio alargado R), `googleIndisponivel` (DA4), e um evento
criado no Portal Municipal sobre o parque de um pedido aceite (UC6.5).

## Desvios em relação ao relatório M2 (a refletir no M3)

1. **idPedido gerado no Gateway**, na fronteira, em nome de {O1.1.i}, e não no {O1.1.c} (DA2). É preciso para o Gateway
   saber a que sessão entregar o push; o exemplo da mensagem 2 do C1 já traz o idPedido.
2. **Zona restrita verificada no F2, não no F1.** A verificação precisa das coordenadas do destino, que só existem depois
   da geocodificação. O F1 valida RN01, os campos obrigatórios e o município.
3. **FA4 do UC1.1**: o F2 publica o erro `FORA_ZONA_RESTRITA`; se o Requerente prosseguir, a App submete um novo pedido
   com `prosseguirForaZona`.
4. **O Serviço de Pedidos guarda a última proposta** que recebe pelo pipe «propostas», além do data sink {O2.3.d}.
   Sem isto, a aceitação podia chegar antes de a proposta estar gravada (corrida entre consumidores independentes).
5. **Kafka com 1 broker** (o relatório prevê 3 nós) e fator de replicação 1, para caber num portátil.
6. **DA10 (escalamento automático) não implementada**: réplicas fixas no compose. Falta escolher a plataforma
   (por exemplo Kubernetes + KEDA, a escalar pelo atraso de consumo).
7. **Compra e Gestão Municipal com 1 réplica** por omissão (o relatório prevê 2); alterável em `.env`.
8. **RNF05**: os simuladores usam JSON simplificado, não DATEX II / GTFS-Realtime reais; o Conector MAP converte para as tabelas.
9. **UC6.5**: se o Requerente não responder, o pedido mantém a proposta anterior (o relatório diz a nova).
10. **Estado `Expirado`** do pedido não é atribuído automaticamente; a expiração é tratada ao aceitar (FA8).
11. **Destino marcado no mapa** (App) e **zona desenhada no mapa** (Portal), com Leaflet (react-leaflet) e
    mosaicos do OpenStreetMap. Com o destino marcado no mapa, a App envia `destinoCoordenadas` no `criarPedido` (e no `editar`)
    e o F2 usa essas coordenadas sem chamar a geocodificação; a verificação de cobertura e de zona restrita mantém-se.
    Para desenhar as zonas no mapa da App, o Gateway materializa a tabela «zonas» (DA9) e responde à ação pública
    `listarZonas` só com o nome, o município e os limites. Sem rede, os mosaicos do mapa não carregam, mas o destino pode sempre ser escrito.

## Por decidir

- Papel da **Neadvance NIOP** no M3 (referida no calendário). A arquitetura não depende dela.
