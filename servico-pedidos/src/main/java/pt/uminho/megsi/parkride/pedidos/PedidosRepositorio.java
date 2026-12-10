package pt.uminho.megsi.parkride.pedidos;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pt.uminho.megsi.parkride.contratos.Coordenadas;
import pt.uminho.megsi.parkride.contratos.Json;
import pt.uminho.megsi.parkride.contratos.pipes.OpcaoProposta;
import pt.uminho.megsi.parkride.contratos.pipes.Pedido;
import pt.uminho.megsi.parkride.contratos.pipes.Proposta;

import java.sql.Timestamp;
import java.util.Map;
import java.util.Optional;

/** {O1.1.d} Pedidos: no Servidor de dados, partido por idPedido (DA7). */
@Repository
public class PedidosRepositorio {
    private final JdbcTemplate jdbc;

    public PedidosRepositorio(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        // bases de dados criadas antes desta coluna existir (o 01-schema.sql só corre num volume novo)
        jdbc.execute("ALTER TABLE pedidos.pedidos ADD COLUMN IF NOT EXISTS pagamento_confirmado boolean DEFAULT false");
    }

    public void registarNovo(Pedido p, String estado) {
        jdbc.update("""
                INSERT INTO pedidos.pedidos (id_pedido, id_requerente, origem_lat, origem_lon, destino, ocupantes,
                  hora_chegada, municipio, estado)
                VALUES (?,?,?,?,?,?,?,?,?)
                ON CONFLICT (id_pedido) DO UPDATE SET destino = EXCLUDED.destino, ocupantes = EXCLUDED.ocupantes,
                  atualizado_em = now()""",
                p.idPedido, p.idRequerente, p.origem.lat(), p.origem.lon(), p.destino, p.ocupantes,
                Timestamp.from(p.horaChegadaPrevista), p.municipio, estado);
    }

    public void registarGeocodificacao(Pedido p) {
        jdbc.update("""
                UPDATE pedidos.pedidos SET destino_formatado = ?, destino_lat = ?, destino_lon = ?, id_zona = ?,
                  municipio = COALESCE(?, municipio), atualizado_em = now() WHERE id_pedido = ?""",
                p.destinoFormatado, p.destinoCoordenadas.lat(), p.destinoCoordenadas.lon(), p.idZona, p.municipio, p.idPedido);
    }

    public void guardarEdicaoPendente(String idPedido, Map<String, Object> edicao) {
        jdbc.update("UPDATE pedidos.pedidos SET edicao_pendente = ?, atualizado_em = now() WHERE id_pedido = ?",
                Json.escrever(edicao), idPedido);
    }

    public Optional<Map<String, Object>> obter(String idPedido) {
        try {
            return Optional.of(jdbc.queryForMap("SELECT * FROM pedidos.pedidos WHERE id_pedido = ?", idPedido));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    public Optional<String> estado(String idPedido) {
        return obter(idPedido).map(r -> (String) r.get("estado"));
    }

    public void definirEstado(String idPedido, String estado) {
        jdbc.update("UPDATE pedidos.pedidos SET estado = ?, atualizado_em = now() WHERE id_pedido = ?", estado, idPedido);
    }

    public void definirEstadoSe(String idPedido, String novo, String... atuais) {
        for (String atual : atuais)
            jdbc.update("UPDATE pedidos.pedidos SET estado = ?, atualizado_em = now() WHERE id_pedido = ? AND estado = ?",
                    novo, idPedido, atual);
    }

    public void registarErro(String idPedido, String codigo) {
        jdbc.update("UPDATE pedidos.pedidos SET ultimo_erro = ?, atualizado_em = now() WHERE id_pedido = ?", codigo, idPedido);
    }

    /** Aceitar uma opção da proposta; aplica a edição pendente, se a houver (UC1.2). */
    public void aceitar(String idPedido, Proposta p, int opcao, OpcaoProposta o) {
        obter(idPedido).map(r -> (String) r.get("edicao_pendente")).filter(s -> s != null && !s.isBlank()).ifPresent(s -> {
            Map<?, ?> e = Json.ler(s, Map.class);
            jdbc.update("""
                    UPDATE pedidos.pedidos SET destino = COALESCE(?, destino), ocupantes = COALESCE(?, ocupantes),
                      destino_formatado = COALESCE(?, destino_formatado), destino_lat = COALESCE(?, destino_lat),
                      destino_lon = COALESCE(?, destino_lon), id_zona = COALESCE(?, id_zona), edicao_pendente = NULL
                    WHERE id_pedido = ?""",
                    e.get("destino"), e.get("ocupantes"), e.get("destinoFormatado"), e.get("destinoLat"),
                    e.get("destinoLon"), e.get("idZona"), idPedido);
        });
        jdbc.update("""
                UPDATE pedidos.pedidos SET estado = ?, id_proposta = ?, opcao = ?, id_parque = ?, nome_parque = ?,
                  carreira = ?, paragem_embarque = ?, atualizado_em = now() WHERE id_pedido = ?""",
                Estados.ACEITE, p.idProposta, opcao, o.idParque, o.nomeParque, o.carreira, o.paragemEmbarque, idPedido);
    }

    public void registarPresenca(String idPedido, String metodo) {
        jdbc.update("UPDATE pedidos.pedidos SET presenca_confirmada = true, metodo_presenca = ?, atualizado_em = now() WHERE id_pedido = ?",
                metodo, idPedido);
    }

    /** Pagamento cobrado: a partir daqui a compra termina em títulos emitidos ou em anulação com reembolso. */
    public void registarPagamento(String idPedido, boolean confirmado) {
        jdbc.update("UPDATE pedidos.pedidos SET pagamento_confirmado = ?, atualizado_em = now() WHERE id_pedido = ?",
                confirmado, idPedido);
    }

    public void registarCodigo(String idPedido, String codigo) {
        jdbc.update("UPDATE pedidos.pedidos SET codigo_promocional = ?, atualizado_em = now() WHERE id_pedido = ?", codigo, idPedido);
    }

    /** RNF06: a localização não é conservada depois de o pedido ser encerrado. */
    public void encerrar(String idPedido, String estado, String titulos) {
        jdbc.update("""
                UPDATE pedidos.pedidos SET estado = ?, titulos = COALESCE(?, titulos), origem_lat = NULL, origem_lon = NULL,
                  atualizado_em = now() WHERE id_pedido = ?""", estado, titulos, idPedido);
    }

    public void guardarUltimaProposta(String idPedido, String json) {
        jdbc.update("UPDATE pedidos.pedidos SET ultima_proposta = ?, atualizado_em = now() WHERE id_pedido = ?", json, idPedido);
    }

    /**
     * Proposta pelo id: primeiro a última recebida pelo próprio serviço (pipe «propostas»), depois o
     * data sink {O2.3.d}. Os dois consumidores são independentes, por isso a aceitação pode chegar
     * antes de qualquer deles: repete durante até 3 s.
     */
    public Optional<Proposta> propostaComEspera(String idPedido, String idProposta) {
        for (int i = 0; i < 30; i++) {
            Optional<Proposta> p = obter(idPedido).map(r -> (String) r.get("ultima_proposta")).filter(s -> s != null)
                    .map(s -> Json.ler(s, Proposta.class)).filter(x -> idProposta.equals(x.idProposta))
                    .or(() -> proposta(idProposta));
            if (p.isPresent()) return p;
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return Optional.empty();
    }

    public Optional<Proposta> proposta(String idProposta) {
        try {
            String json = jdbc.queryForObject("SELECT conteudo FROM recomendacao.propostas WHERE id_proposta = ?",
                    String.class, idProposta);
            return Optional.ofNullable(Json.ler(json, Proposta.class));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    public static Pedido paraPipe(Map<String, Object> r) {
        Pedido p = new Pedido();
        p.idPedido = (String) r.get("id_pedido");
        p.idRequerente = (String) r.get("id_requerente");
        Double lat = (Double) r.get("origem_lat"), lon = (Double) r.get("origem_lon");
        if (lat != null && lon != null) p.origem = new Coordenadas(lat, lon);
        p.destino = (String) r.get("destino");
        Double dLat = (Double) r.get("destino_lat"), dLon = (Double) r.get("destino_lon");
        if (dLat != null && dLon != null) p.destinoCoordenadas = new Coordenadas(dLat, dLon);
        p.ocupantes = (Integer) r.get("ocupantes");
        Object h = r.get("hora_chegada");
        if (h instanceof Timestamp ts) p.horaChegadaPrevista = ts.toInstant();
        else if (h instanceof java.time.OffsetDateTime odt) p.horaChegadaPrevista = odt.toInstant();
        p.prosseguirForaZona = true;
        return p;
    }
}
