package pt.uminho.megsi.parkride.contratos.pipes;

import java.util.ArrayList;
import java.util.List;

public class SemProposta {
    public String idPedido;
    /** SEM_VAGAS | ACIMA_TEMPO_MAXIMO | SEM_COMBINACOES */
    public String motivo;
    public Integer tempoMaximoMin;
    public List<Combinacao> combinacoesRecebidas = new ArrayList<>();
    public ResumoPedido pedido;
}
