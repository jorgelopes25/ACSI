package pt.uminho.megsi.parkride.contratos.pipes;

import java.time.Instant;
import java.util.List;

/** Pipe «erro» (DA5). */
public class Erro {
    public String idPedido;
    public String filterOrigem;
    public String codigoErro;
    public String mensagem;
    public Instant dataHora;
    public List<String> sugestoes;

    public static Erro de(String idPedido, String filter, String codigo, String mensagem) {
        Erro e = new Erro();
        e.idPedido = idPedido;
        e.filterOrigem = filter;
        e.codigoErro = codigo;
        e.mensagem = mensagem;
        e.dataHora = Instant.now();
        return e;
    }
}
