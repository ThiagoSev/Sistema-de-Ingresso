package br.com.ingressos.dao;

import br.com.ingressos.service.RegraNegocioException;
import br.com.ingressos.util.Json;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HexFormat;
import java.util.UUID;

public class IdempotenciaDAO {
    public <T> T executar(
            Connection connection,
            long usuarioId,
            String operacao,
            UUID chave,
            String entrada,
            Class<T> tipo,
            br.com.ingressos.config.Transacoes.Trabalho<T> trabalho
    ) throws SQLException {
        RegraNegocioException.exigir(chave != null, "Informe uma chave de idempotência UUID.");

        String hash = hash(entrada);

        try (var statement = Sql.preparar(connection, """
                SELECT hash_requisicao, resposta FROM operacao_idempotente
                WHERE id_usuario = ? AND operacao = ? AND chave = ?
                """, usuarioId, operacao, chave);
             var result = statement.executeQuery()) {
            if (result.next()) {
                if (!hash.equals(result.getString(1))) {
                    throw RegraNegocioException.conflito("CHAVE_REUTILIZADA",
                            "Esta chave de idempotência já foi usada com outros dados.");
                }

                return Json.GSON.fromJson(result.getString(2), tipo);
            }
        }

        T resposta = trabalho.executar(connection);

        Sql.atualizar(connection, """
                INSERT INTO operacao_idempotente(id_usuario, operacao, chave, hash_requisicao, codigo_http, resposta)
                VALUES (?, ?, ?, ?, 200, ?::jsonb)
                """, usuarioId, operacao, chave, hash, Json.GSON.toJson(resposta));

        return resposta;
    }

    private String hash(String entrada) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(entrada.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 não está disponível.", exception);
        }
    }
}
