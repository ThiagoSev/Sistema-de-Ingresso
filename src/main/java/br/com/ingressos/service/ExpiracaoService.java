package br.com.ingressos.service;

import br.com.ingressos.config.ConnectionFactory;
import br.com.ingressos.config.DatabaseConfig;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ExpiracaoService {
    private final ConnectionFactory conexoes;
    private final ContextoCompra contexto;

    public ExpiracaoService() { this(DatabaseConfig::getConnection); }
    public ExpiracaoService(ConnectionFactory conexoes) {
        this.conexoes = conexoes;
        this.contexto = new ContextoCompra(conexoes);
    }

    /** Lotes limitados; cada usuário usa a mesma ordem de bloqueios do carrinho. */
    public int executarLote() throws SQLException {
        List<Long> usuarios = new ArrayList<>();
        try (var connection = conexoes.abrir(); var statement = connection.createStatement();
             var result = statement.executeQuery("""
                     SELECT id_usuario FROM (
                         SELECT id_usuario FROM reserva WHERE status = 1 AND data_hora_expiracao <= clock_timestamp()
                         UNION
                         SELECT id_usuario FROM pedido WHERE status = 1 AND data_hora_expiracao <= clock_timestamp()
                     ) vencidos ORDER BY id_usuario LIMIT 100
                     """)) {
            while (result.next()) usuarios.add(result.getLong(1));
        }
        for (long usuario : usuarios) contexto.executar(usuario, List.of(), (connection, tipos) -> null);
        return usuarios.size();
    }
}
