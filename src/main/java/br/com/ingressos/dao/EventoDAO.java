package br.com.ingressos.dao;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class EventoDAO {
    public record TipoIngresso(long id, String descricao, BigDecimal preco, long disponiveis) { }

    public record Evento(long id, String nome, String descricao, Instant inicio, Instant fim,
                         String cidade, String estado, List<TipoIngresso> tiposIngresso) { }

    public List<Evento> listarDisponiveis(Connection connection) throws SQLException {
        Map<Long, EventoEmConstrucao> eventos = new LinkedHashMap<>();
        try (var statement = connection.prepareStatement("""
                SELECT e.id AS evento_id, e.nome, e.descricao, e.data_hora_inicio, e.data_hora_fim,
                       a.cidade, a.estado, t.id AS tipo_ingresso_id,
                       t.descricao AS tipo_ingresso_descricao, t.preco AS tipo_preco,
                       t.quantidade_total
                           - (SELECT COUNT(*) FROM ingresso i WHERE i.id_tipo_ingresso = t.id)
                           - (SELECT COALESCE(SUM(r.quantidade), 0)
                              FROM reserva r
                              WHERE r.id_tipo_ingresso = t.id
                                AND r.status = 1
                                AND r.data_hora_expiracao > clock_timestamp()) AS disponiveis
                FROM evento e
                JOIN tipo_ingresso t ON t.id_evento = e.id
                LEFT JOIN endereco a ON a.id = e.id_endereco
                WHERE e.status = 2
                  AND e.data_hora_inicio > clock_timestamp()
                  AND t.quantidade_total
                      - (SELECT COUNT(*) FROM ingresso i WHERE i.id_tipo_ingresso = t.id)
                      - (SELECT COALESCE(SUM(r.quantidade), 0)
                         FROM reserva r
                         WHERE r.id_tipo_ingresso = t.id
                           AND r.status = 1
                           AND r.data_hora_expiracao > clock_timestamp()) > 0
                ORDER BY e.data_hora_inicio, e.id, t.id
                """); var result = statement.executeQuery()) {
            while (result.next()) {
                long eventoId = result.getLong("evento_id");
                EventoEmConstrucao evento = eventos.get(eventoId);
                if (evento == null) {
                    evento = new EventoEmConstrucao(
                            eventoId,
                            result.getString("nome"),
                            result.getString("descricao"),
                            instante(result, "data_hora_inicio"),
                            instante(result, "data_hora_fim"),
                            result.getString("cidade"),
                            result.getString("estado"));
                    eventos.put(eventoId, evento);
                }
                evento.tipos.add(new TipoIngresso(
                        result.getLong("tipo_ingresso_id"),
                        result.getString("tipo_ingresso_descricao"),
                        result.getBigDecimal("tipo_preco"),
                        result.getLong("disponiveis")));
            }
        }
        return eventos.values().stream().map(EventoEmConstrucao::construir).toList();
    }

    private static Instant instante(java.sql.ResultSet result, String coluna) throws SQLException {
        var valor = result.getTimestamp(coluna);
        return valor == null ? null : valor.toInstant();
    }

    private static final class EventoEmConstrucao {
        private final long id;
        private final String nome;
        private final String descricao;
        private final Instant inicio;
        private final Instant fim;
        private final String cidade;
        private final String estado;
        private final List<TipoIngresso> tipos = new ArrayList<>();

        private EventoEmConstrucao(long id, String nome, String descricao, Instant inicio,
                                   Instant fim, String cidade, String estado) {
            this.id = id;
            this.nome = nome;
            this.descricao = descricao;
            this.inicio = inicio;
            this.fim = fim;
            this.cidade = cidade;
            this.estado = estado;
        }

        private Evento construir() {
            return new Evento(id, nome, descricao, inicio, fim, cidade, estado, List.copyOf(tipos));
        }
    }
}
