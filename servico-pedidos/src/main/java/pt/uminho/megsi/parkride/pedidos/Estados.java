package pt.uminho.megsi.parkride.pedidos;

/** Estados do pedido (Glossário). */
public final class Estados {
    private Estados() {}
    public static final String SUBMETIDO = "Submetido";
    public static final String PROPOSTA_APRESENTADA = "Proposta apresentada";
    public static final String SEM_PROPOSTA = "Sem proposta";
    public static final String ACEITE = "Aceite";
    public static final String CONCLUIDO = "Concluído";
    public static final String COMPRA_ANULADA = "Compra anulada";
    public static final String CANCELADO = "Cancelado";
    public static final String EXPIRADO = "Expirado";
}
