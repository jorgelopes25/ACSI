package pt.uminho.megsi.parkride.contratos;

import java.util.List;

/** Os 20 tópicos do canal de mensagens (DA8, secção 10.11.4.1). */
public final class Topicos {
    private Topicos() {}

    // 9 pipes do pipeline (10 partições, chave idPedido)
    public static final String PEDIDO = "pedido";
    public static final String PEDIDO_VALIDADO = "pedido-validado";
    public static final String PEDIDO_GEOCODIFICADO = "pedido-geocodificado";
    public static final String PARQUES_CANDIDATOS = "parques-candidatos";
    public static final String COMBINACOES = "combinacoes";
    public static final String COMBINACOES_COM_TEMPOS = "combinacoes-com-tempos";
    public static final String SEM_PROPOSTA = "sem-proposta";
    public static final String PROPOSTAS = "propostas";
    public static final String ERRO = "erro";

    // 4 tabelas compactadas (DA3)
    public static final String OCUPACAO = "ocupacao";
    public static final String HORARIOS = "horarios";
    public static final String ZONAS = "zonas";
    public static final String BLOQUEIOS = "bloqueios";

    // 7 de comandos e eventos
    public static final String COMANDOS_PEDIDO = "comandos-pedido";
    public static final String COMANDOS_COMPRA = "comandos-compra";
    public static final String EVENTOS_COMPRA = "eventos-compra";
    public static final String PEDIDOS_BILHETICA = "pedidos-bilhetica";
    public static final String RESPOSTAS_BILHETICA = "respostas-bilhetica";
    public static final String COMANDOS_MUNICIPAIS = "comandos-municipais";
    public static final String NOTIFICACOES = "notificacoes";

    public static final List<String> PIPES = List.of(PEDIDO, PEDIDO_VALIDADO, PEDIDO_GEOCODIFICADO,
            PARQUES_CANDIDATOS, COMBINACOES, COMBINACOES_COM_TEMPOS, SEM_PROPOSTA, PROPOSTAS, ERRO);
    public static final List<String> TABELAS = List.of(OCUPACAO, HORARIOS, ZONAS, BLOQUEIOS);
    public static final List<String> COMANDOS_E_EVENTOS = List.of(COMANDOS_PEDIDO, COMANDOS_COMPRA,
            EVENTOS_COMPRA, PEDIDOS_BILHETICA, RESPOSTAS_BILHETICA, COMANDOS_MUNICIPAIS, NOTIFICACOES);
}
