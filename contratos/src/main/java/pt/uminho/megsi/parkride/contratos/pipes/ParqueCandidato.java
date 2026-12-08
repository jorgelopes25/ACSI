package pt.uminho.megsi.parkride.contratos.pipes;

import pt.uminho.megsi.parkride.contratos.Coordenadas;

import java.time.Instant;

public class ParqueCandidato {
    public String idParque;
    public String nome;
    public Coordenadas posicao;
    public Integer vagasLivres;
    public String paragemAssociada;
    public Instant horaLeitura;
    public Long idadeLeituraSeg;
    public Boolean estimado;
    public Boolean dentroRaioNormal;
}
