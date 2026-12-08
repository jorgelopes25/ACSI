package pt.uminho.megsi.parkride.contratos.tabelas;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Tabela «horários» (chave carreira), publicada pelo Conector MAP. */
public class Carreira {
    public String carreira;
    public String nome;
    public String operador;
    public List<Paragem> paragens = new ArrayList<>();
    public List<Partida> partidas = new ArrayList<>();
    public Instant horaLeitura;
}
