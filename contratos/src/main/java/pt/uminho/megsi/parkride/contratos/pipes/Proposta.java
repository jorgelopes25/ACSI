package pt.uminho.megsi.parkride.contratos.pipes;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Pipe «propostas»: entra no data sink {O2.3.d} e é entregue por push ao {O1.1.i}. */
public class Proposta {
    public String idPedido;
    public String idProposta;
    public OpcaoProposta proposta;
    public List<OpcaoProposta> alternativas = new ArrayList<>();
    public Map<String, Object> criteriosRelaxados;
    public Instant validaAte;
    public Boolean estimada;
    public String motivoEstimativa;
    public Boolean alternativa;
    public Instant geradaEm;

    /** opção 0 = proposta; 1..n = alternativas. */
    public OpcaoProposta opcao(int i) {
        if (i <= 0) return proposta;
        return i - 1 < alternativas.size() ? alternativas.get(i - 1) : null;
    }
}
