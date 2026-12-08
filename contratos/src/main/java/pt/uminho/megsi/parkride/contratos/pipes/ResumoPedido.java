package pt.uminho.megsi.parkride.contratos.pipes;

import pt.uminho.megsi.parkride.contratos.Coordenadas;

import java.time.Instant;

/** Resumo do pedido levado nos pipes a jusante do F3. */
public class ResumoPedido {
    public Coordenadas origem;
    public Coordenadas destinoCoordenadas;
    public Integer ocupantes;
    public Instant horaChegadaPrevista;
}
