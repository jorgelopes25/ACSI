package pt.uminho.megsi.parkride.contratos.tabelas;

import pt.uminho.megsi.parkride.contratos.Coordenadas;

public class Paragem {
    public String id;
    public String nome;
    public Coordenadas posicao;
    /** Minutos desde a primeira paragem da carreira. */
    public Integer offsetMin;
}
