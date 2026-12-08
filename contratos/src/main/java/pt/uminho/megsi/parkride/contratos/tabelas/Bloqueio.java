package pt.uminho.megsi.parkride.contratos.tabelas;

import java.time.Instant;
import java.util.List;

/** Tabela «bloqueios» (chave idEvento), publicada pelo Serviço de Gestão Municipal. */
public class Bloqueio {
    public String idEvento;
    public String nome;
    public List<String> parquesAfetados;
    public Instant inicio;
    public Instant fim;
    /** bloquear | libertar */
    public String efeito;
    public Instant atualizadoEm;

    public boolean ativoEm(Instant t) {
        return t != null && inicio != null && fim != null && !t.isBefore(inicio) && !t.isAfter(fim);
    }
}
