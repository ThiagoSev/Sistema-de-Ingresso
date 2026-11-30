package br.com.ingressos.dao;

import br.com.ingressos.service.RegraNegocioException;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class EstoqueDAO {
    public record Tipo(long id, long eventoId, BigDecimal preco, int capacidade,
                       int statusEvento, Instant inicio) { }

    /** Ordem global: usuário, eventos em ordem de ID, tipos em ordem de ID. */
    public Map<Long, Tipo> bloquear(Connection connection, Collection<Long> tipos) throws SQLException {
        List<Long> ids = tipos.stream().distinct().sorted().toList();

        if (ids.isEmpty()) {
            return Map.of();
        }

        List<Long> eventos = new ArrayList<>();

        try (var statement = Sql.preparar(connection,
                "SELECT DISTINCT id_evento FROM tipo_ingresso WHERE id IN (" + Sql.marcadores(ids.size())
                        + ") ORDER BY id_evento", ids.toArray());
             var result = statement.executeQuery()) {
            while (result.next()) {
                eventos.add(result.getLong(1));
            }
        }

        if (!eventos.isEmpty()) {
            try (var statement = Sql.preparar(connection,
                    "SELECT id FROM evento WHERE id IN (" + Sql.marcadores(eventos.size())
                            + ") ORDER BY id FOR UPDATE", eventos.toArray());
                 var result = statement.executeQuery()) {
                while (result.next()) {
                    /* Adquirir todos os bloqueios antes de consultar saldo. */
                }
            }
        }

        Map<Long, Tipo> encontrados = new LinkedHashMap<>();

        try (var statement = Sql.preparar(connection, """
                SELECT t.id, t.id_evento, t.preco, t.quantidade_total, e.status, e.data_hora_inicio
                FROM tipo_ingresso t JOIN evento e ON e.id = t.id_evento
                WHERE t.id IN (
                """ + Sql.marcadores(ids.size()) + ") ORDER BY t.id FOR UPDATE OF t", ids.toArray());
             var result = statement.executeQuery()) {
            while (result.next()) {
                Tipo tipo = new Tipo(result.getLong(1), result.getLong(2), result.getBigDecimal(3),
                        result.getInt(4), result.getInt(5), result.getTimestamp(6).toInstant());

                // Mudança concorrente da associação do tipo ao evento exige uma nova tentativa.
                if (!eventos.contains(tipo.eventoId())) {
                    throw RegraNegocioException.conflito("EVENTO_ALTERADO", "O evento foi alterado. Tente novamente.");
                }

                encontrados.put(tipo.id(), tipo);
            }
        }

        return encontrados;
    }

    public long disponivel(Connection connection, Tipo tipo) throws SQLException {
        // Comandos separados do bloqueio enxergam o commit de quem estava na frente.
        return Sql.numero(connection, "SELECT " + sqlDisponivel("?", "?"),
                tipo.capacidade(), tipo.id(), tipo.id());
    }

    /** Fragmento interno: os argumentos são expressões SQL constantes, nunca dados do usuário. */
    static String sqlDisponivel(String capacidade, String tipoId) {
        return """
                (%s::bigint
                  - (SELECT COUNT(*) FROM ingresso WHERE id_tipo_ingresso = %s)
                  - (SELECT COALESCE(SUM(quantidade), 0) FROM reserva
                     WHERE id_tipo_ingresso = %s AND status = 1
                       AND data_hora_expiracao > clock_timestamp()))
                """.formatted(capacidade, tipoId, tipoId);
    }

    public Instant agora(Connection connection) throws SQLException {
        try (var statement = connection.createStatement();
             var result = statement.executeQuery("SELECT clock_timestamp()")) {
            result.next();

            return result.getTimestamp(1).toInstant();
        }
    }
}
