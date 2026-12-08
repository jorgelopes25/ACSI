package pt.uminho.megsi.parkride.contratos.tabelas;

import pt.uminho.megsi.parkride.contratos.Coordenadas;

import java.time.Instant;

/** Tabela «ocupação» (chave idParque), publicada pelo Conector MAP. */
public class Parque {
    public String idParque;
    public String nome;
    public String municipio;
    public Coordenadas posicao;
    public Integer capacidade;
    public Integer vagasLivres;
    public String paragemAssociada;
    public Instant horaLeitura;
}
