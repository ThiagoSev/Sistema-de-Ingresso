package br.com.ingressos.dao;

import br.com.ingressos.config.DatabaseConfig;
import br.com.ingressos.model.EventoCalendario;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Consulta os eventos que alimentam o calendário do usuário.
 */
public class CalendarioDAO {

    // Códigos de status definidos nos comentários de banco.sql.
    private static final int EVENTO_PUBLICADO = 2;
    private static final int PEDIDO_CONCLUIDO = 2;

    /**
     * Uma linha por evento e tipo de ingresso. Considera somente ingressos que
     * pertencem ao usuário (id_dono), de pedidos concluídos, para eventos publicados
     * que ainda não terminaram (sem data de fim, vale a data de início).
     * Os campos de evento/endereco/tipo_ingresso dependem das chaves primárias
     * agrupadas, o que o PostgreSQL aceita sem repeti-los no GROUP BY.
     */
    private static final String SQL_EVENTOS_FUTUROS = """
            SELECT e.id, e.nome, e.idade_minima, e.data_hora_inicio, e.data_hora_fim,
                   en.rua, en.numero, en.bairro, en.cidade, en.estado,
                   t.descricao AS tipo_ingresso, COUNT(i.id) AS quantidade
              FROM ingresso i
              JOIN pedido p ON p.id = i.id_pedido
              JOIN tipo_ingresso t ON t.id = i.id_tipo_ingresso
              JOIN evento e ON e.id = t.id_evento
              LEFT JOIN endereco en ON en.id = e.id_endereco
             WHERE i.id_dono = ?
               AND p.status = ?
               AND e.status = ?
               AND COALESCE(e.data_hora_fim, e.data_hora_inicio) >= ?
             GROUP BY e.id, en.id, t.id
             ORDER BY e.data_hora_inicio, e.id, t.id
            """;

    /**
     * @param agora instante de referência: eventos já encerrados antes dele são ignorados
     * @param fuso  fuso em que as datas dos eventos serão apresentadas
     * @return eventos ordenados do mais próximo ao mais distante, cada um com a
     *         quantidade de ingressos do usuário por tipo
     * @throws SQLException em falha de conexão ou de consulta
     */
    public List<EventoCalendario> listarEventosFuturos(long idUsuario, OffsetDateTime agora,
                                                       ZoneId fuso) throws SQLException {
        Map<Long, EventoCalendario> eventos = new LinkedHashMap<>();

        try (Connection connection = DatabaseConfig.getConnection();
             PreparedStatement statement = connection.prepareStatement(SQL_EVENTOS_FUTUROS)) {
            statement.setLong(1, idUsuario);
            statement.setInt(2, PEDIDO_CONCLUIDO);
            statement.setInt(3, EVENTO_PUBLICADO);
            statement.setObject(4, agora);

            try (ResultSet resultado = statement.executeQuery()) {
                while (resultado.next()) {
                    long idEvento = resultado.getLong("id");
                    EventoCalendario evento = eventos.get(idEvento);
                    if (evento == null) {
                        evento = criarEvento(resultado, fuso);
                        eventos.put(idEvento, evento);
                    }
                    evento.adicionarIngressos(
                            resultado.getString("tipo_ingresso"), resultado.getInt("quantidade"));
                }
            }
        }
        return new ArrayList<>(eventos.values());
    }

    private static EventoCalendario criarEvento(ResultSet resultado, ZoneId fuso) throws SQLException {
        OffsetDateTime inicio = resultado.getObject("data_hora_inicio", OffsetDateTime.class);
        OffsetDateTime fim = resultado.getObject("data_hora_fim", OffsetDateTime.class);
        return new EventoCalendario(
                resultado.getLong("id"),
                resultado.getString("nome"),
                resultado.getInt("idade_minima"),
                inicio.atZoneSameInstant(fuso),
                fim == null ? null : fim.atZoneSameInstant(fuso),
                montarLocal(resultado));
    }

    /** Ex.: "Rua Augusta, 1200 - Consolação, São Paulo - SP"; {@code null} sem endereço. */
    private static String montarLocal(ResultSet resultado) throws SQLException {
        String cidade = textoOuNulo(resultado.getString("cidade"));
        if (cidade == null) {
            return null;
        }
        StringJoiner logradouro = new StringJoiner(", ");
        adicionar(logradouro, resultado.getString("rua"));
        adicionar(logradouro, resultado.getString("numero"));
        String bairro = textoOuNulo(resultado.getString("bairro"));
        String estado = textoOuNulo(resultado.getString("estado"));

        StringJoiner local = new StringJoiner(", ");
        if (logradouro.length() > 0) {
            local.add(bairro == null ? logradouro.toString() : logradouro + " - " + bairro);
        } else if (bairro != null) {
            local.add(bairro);
        }
        local.add(estado == null ? cidade : cidade + " - " + estado);
        return local.toString();
    }

    private static void adicionar(StringJoiner juntador, String valor) {
        String texto = textoOuNulo(valor);
        if (texto != null) {
            juntador.add(texto);
        }
    }

    private static String textoOuNulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
