package br.com.ingressos.model;

import java.math.BigDecimal;
import java.time.Instant;

public record ItemCarrinho(long reservaId, long tipoIngressoId, long eventoId,
                           String eventoNome, String descricao, int quantidade,
                           BigDecimal precoUnitario, Instant expiraEm, BigDecimal subtotal) {
    public ItemCarrinho {
        subtotal = precoUnitario.multiply(BigDecimal.valueOf(quantidade));
    }

    public ItemCarrinho(long reservaId, long tipoIngressoId, long eventoId, String eventoNome,
                        String descricao, int quantidade, BigDecimal precoUnitario, Instant expiraEm) {
        this(reservaId, tipoIngressoId, eventoId, eventoNome, descricao, quantidade, precoUnitario, expiraEm, null);
    }
}
