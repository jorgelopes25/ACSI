package pt.uminho.megsi.parkride.contratos.tabelas;

import java.time.Instant;

/** Partida da primeira paragem: hora prevista (GTFS) e, se houver, em tempo real. */
public class Partida {
    public Instant prevista;
    public Instant tempoReal;
}
