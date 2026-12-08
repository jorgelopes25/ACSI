package pt.uminho.megsi.parkride.contratos.tabelas;

import java.time.Instant;
import java.util.List;

/** Tabela «zonas» (chave idZona), publicada pelo Serviço de Gestão Municipal. */
public class Zona {
    public String idZona;
    public String nome;
    public String municipio;
    /** Polígono como lista de [lat, lon]. */
    public List<List<Double>> limites;
    public Instant inicio;
    public Instant fim;
    public Instant atualizadoEm;
}
