#!/bin/bash
# Cria os 20 tópicos (DA8): 9 pipes com 10 partições, 4 tabelas compactadas, 7 de comandos e eventos.
set -e
BS=${KAFKA_BOOTSTRAP:-kafka:9092}
K=/opt/kafka/bin/kafka-topics.sh
PARTICOES=${PARTICOES:-10}

criar() { $K --bootstrap-server "$BS" --create --if-not-exists --topic "$1" --partitions "$2" --replication-factor 1 "${@:3}"; }

for t in pedido pedido-validado pedido-geocodificado parques-candidatos combinacoes combinacoes-com-tempos sem-proposta propostas erro; do
  criar "$t" "$PARTICOES" --config retention.ms=604800000
done
for t in ocupacao horarios zonas bloqueios; do
  criar "$t" 1 --config cleanup.policy=compact --config min.cleanable.dirty.ratio=0.1 --config segment.ms=60000
done
for t in comandos-pedido comandos-compra eventos-compra pedidos-bilhetica respostas-bilhetica comandos-municipais notificacoes; do
  criar "$t" "$PARTICOES"
done
echo "Tópicos:"; $K --bootstrap-server "$BS" --list
