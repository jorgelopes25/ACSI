package pt.uminho.megsi.parkride.contratos.pipes;

import pt.uminho.megsi.parkride.contratos.Coordenadas;

import java.time.Instant;

public class OpcaoProposta {
    public String idParque;
    public String nomeParque;
    public Coordenadas posicaoParque;
    public String carreira;
    public String paragemEmbarque;
    public String paragemSaida;
    public Instant proximaPartida;
    public Integer tempoCarroMin;
    public Integer esperaMin;
    public Integer viagemMin;
    public Integer tempoPeMin;
    public Integer tempoTotalMin;
    public Instant chegadaEstimada;
    public Integer vagasLivres;
    public Boolean estimada;
    public Boolean acimaTempoMaximo;
}
