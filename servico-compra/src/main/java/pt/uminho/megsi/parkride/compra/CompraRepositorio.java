package pt.uminho.megsi.parkride.compra;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class CompraRepositorio {
    private final JdbcTemplate jdbc;

    public CompraRepositorio(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Leitura do pedido em {O1.1.d} (só leitura, DA7). */
    public Optional<Map<String, Object>> pedido(String idPedido) {
        return um("SELECT * FROM pedidos.pedidos WHERE id_pedido = ?", idPedido);
    }

    public Optional<Map<String, Object>> compra(String idPedido) {
        return um("SELECT * FROM compra.compras WHERE id_pedido = ?", idPedido);
    }

    public Optional<String> estado(String idPedido) {
        return compra(idPedido).map(r -> (String) r.get("estado"));
    }

    public void iniciar(String idPedido, int nTitulos, String idParque, String carreira, String paragem) {
        jdbc.update("""
                INSERT INTO compra.compras (id_pedido, estado, n_titulos, id_parque, carreira, paragem_embarque)
                VALUES (?,?,?,?,?,?)
                ON CONFLICT (id_pedido) DO UPDATE SET estado = EXCLUDED.estado, n_titulos = EXCLUDED.n_titulos,
                  id_parque = EXCLUDED.id_parque, carreira = EXCLUDED.carreira, paragem_embarque = EXCLUDED.paragem_embarque,
                  metodo_presenca = NULL, preco_total = NULL, desconto = NULL, id_transacao = NULL, atualizado_em = now()""",
                idPedido, Estados.A_CONFIRMAR_PRESENCA, nTitulos, idParque, carreira, paragem);
    }

    public void estado(String idPedido, String estado) {
        jdbc.update("UPDATE compra.compras SET estado = ?, atualizado_em = now() WHERE id_pedido = ?", estado, idPedido);
    }

    public void presenca(String idPedido, String metodo) {
        jdbc.update("UPDATE compra.compras SET metodo_presenca = ?, estado = ?, atualizado_em = now() WHERE id_pedido = ?",
                metodo, Estados.A_OBTER_CODIGO, idPedido);
    }

    public void codigo(String idPedido, String codigo, Integer descontoPercent) {
        jdbc.update("UPDATE compra.compras SET codigo = ?, desconto_percent = ?, estado = ?, atualizado_em = now() WHERE id_pedido = ?",
                codigo, descontoPercent, Estados.A_OBTER_PRECO, idPedido);
    }

    public void preco(String idPedido, BigDecimal total, BigDecimal desconto) {
        jdbc.update("UPDATE compra.compras SET preco_total = ?, desconto = ?, estado = ?, atualizado_em = now() WHERE id_pedido = ?",
                total, desconto, Estados.RESUMO_APRESENTADO, idPedido);
    }

    public void transacao(String idPedido, String idTransacao) {
        jdbc.update("UPDATE compra.compras SET id_transacao = ?, estado = ?, atualizado_em = now() WHERE id_pedido = ?",
                idTransacao, Estados.A_EMITIR, idPedido);
    }

    /** {O3.3.d} Títulos de transporte, com o QR code assinado pelo operador (RNF09). */
    public void guardarTitulo(String idPedido, String idTitulo, String qr) {
        jdbc.update("INSERT INTO compra.titulos (id_titulo, id_pedido, qr_code) VALUES (?,?,?) ON CONFLICT DO NOTHING",
                idTitulo, idPedido, qr);
    }

    public List<Map<String, Object>> titulos(String idPedido) {
        return jdbc.queryForList("SELECT id_titulo AS \"idTitulo\", qr_code AS \"qrCode\" FROM compra.titulos WHERE id_pedido = ? ORDER BY id_titulo", idPedido);
    }

    /** {O4.2.d} Paragens e QR codes. */
    public Optional<Map<String, Object>> paragemPorQr(String codigo) {
        return um("SELECT * FROM compra.paragens WHERE codigo_qr = ?", codigo);
    }

    private Optional<Map<String, Object>> um(String sql, Object arg) {
        try {
            return Optional.of(jdbc.queryForMap(sql, arg));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }
}
