package pt.uminho.megsi.parkride.municipal;

import com.fasterxml.jackson.core.type.TypeReference;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import pt.uminho.megsi.parkride.contratos.Json;
import pt.uminho.megsi.parkride.contratos.tabelas.Bloqueio;
import pt.uminho.megsi.parkride.contratos.tabelas.Zona;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class MunicipalRepositorio {
    private final JdbcTemplate jdbc;

    public MunicipalRepositorio(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // {O5.1.d} Zonas de acesso restrito
    public List<Zona> zonas() {
        return jdbc.query("SELECT * FROM municipal.zonas ORDER BY municipio, nome", (rs, i) -> zona(rs));
    }

    public Optional<Zona> zona(String id) {
        return zonas().stream().filter(z -> z.idZona.equals(id)).findFirst();
    }

    public void guardarZona(Zona z) {
        jdbc.update("""
                INSERT INTO municipal.zonas (id_zona, nome, municipio, limites, inicio, fim, atualizado_em) VALUES (?,?,?,?,?,?,now())
                ON CONFLICT (id_zona) DO UPDATE SET nome = EXCLUDED.nome, municipio = EXCLUDED.municipio,
                  limites = EXCLUDED.limites, inicio = EXCLUDED.inicio, fim = EXCLUDED.fim, atualizado_em = now()""",
                z.idZona, z.nome, z.municipio, Json.escrever(z.limites), ts(z.inicio), ts(z.fim));
    }

    public void eliminarZona(String id) {
        jdbc.update("DELETE FROM municipal.zonas WHERE id_zona = ?", id);
    }

    public int pedidosAtivosNaZona(String idZona) {
        Integer n = jdbc.queryForObject("""
                SELECT count(*) FROM pedidos.pedidos WHERE id_zona = ?
                  AND estado IN ('Submetido','Proposta apresentada','Aceite')""", Integer.class, idZona);
        return n == null ? 0 : n;
    }

    // {O6.1.d} Eventos
    public List<Bloqueio> eventos() {
        return jdbc.query("SELECT * FROM municipal.eventos ORDER BY inicio", (rs, i) -> evento(rs));
    }

    public Optional<Bloqueio> evento(String id) {
        return eventos().stream().filter(e -> e.idEvento.equals(id)).findFirst();
    }

    public void guardarEvento(Bloqueio e) {
        jdbc.update("""
                INSERT INTO municipal.eventos (id_evento, nome, parques, inicio, fim, efeito, atualizado_em) VALUES (?,?,?,?,?,?,now())
                ON CONFLICT (id_evento) DO UPDATE SET nome = EXCLUDED.nome, parques = EXCLUDED.parques,
                  inicio = EXCLUDED.inicio, fim = EXCLUDED.fim, efeito = EXCLUDED.efeito, atualizado_em = now()""",
                e.idEvento, e.nome, Json.escrever(e.parquesAfetados), ts(e.inicio), ts(e.fim), e.efeito);
    }

    public void eliminarEvento(String id) {
        jdbc.update("DELETE FROM municipal.eventos WHERE id_evento = ?", id);
    }

    /** UC6.5: pedidos aceites num parque bloqueado durante o evento (leitura entre partições, DA7). */
    public List<Map<String, Object>> pedidosAfetados(Bloqueio e) {
        if (!"bloquear".equals(e.efeito) || e.parquesAfetados == null || e.parquesAfetados.isEmpty()) return List.of();
        String marcas = String.join(",", e.parquesAfetados.stream().map(x -> "?").toList());
        Object[] args = new Object[e.parquesAfetados.size() + 2];
        for (int i = 0; i < e.parquesAfetados.size(); i++) args[i] = e.parquesAfetados.get(i);
        args[args.length - 2] = ts(e.inicio);
        args[args.length - 1] = ts(e.fim);
        return jdbc.queryForList("SELECT * FROM pedidos.pedidos WHERE estado = 'Aceite' AND id_parque IN (" + marcas
                + ") AND hora_chegada BETWEEN ? AND ?", args);
    }

    private static Zona zona(ResultSet rs) throws SQLException {
        Zona z = new Zona();
        z.idZona = rs.getString("id_zona");
        z.nome = rs.getString("nome");
        z.municipio = rs.getString("municipio");
        z.limites = lerJson(rs.getString("limites"), new TypeReference<>() {});
        z.inicio = instante(rs.getTimestamp("inicio"));
        z.fim = instante(rs.getTimestamp("fim"));
        z.atualizadoEm = instante(rs.getTimestamp("atualizado_em"));
        return z;
    }

    private static Bloqueio evento(ResultSet rs) throws SQLException {
        Bloqueio b = new Bloqueio();
        b.idEvento = rs.getString("id_evento");
        b.nome = rs.getString("nome");
        b.parquesAfetados = lerJson(rs.getString("parques"), new TypeReference<>() {});
        b.inicio = instante(rs.getTimestamp("inicio"));
        b.fim = instante(rs.getTimestamp("fim"));
        b.efeito = rs.getString("efeito");
        b.atualizadoEm = instante(rs.getTimestamp("atualizado_em"));
        return b;
    }

    private static <T> T lerJson(String s, TypeReference<T> t) {
        try {
            return s == null ? null : Json.MAPPER.readValue(s, t);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static Instant instante(Timestamp t) {
        return t == null ? null : t.toInstant();
    }

    private static Timestamp ts(Instant i) {
        return i == null ? null : Timestamp.from(i);
    }
}
