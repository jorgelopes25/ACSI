package pt.uminho.megsi.parkride.contratos.streams;

/** Saída de um filter: o tópico de destino e o valor (pipe, erro ou notificação). */
public record Saida(String topico, Object valor) {}
