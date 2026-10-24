package br.com.ingressos.model;

import java.math.BigDecimal;
import java.time.Instant;

public record ItemCarrinho(long reservaId, long tipoIngressoId, long eventoId,
                           String eventoNome, String descricao, int quantidade,
                           BigDecimal precoUnitario, Instant expiraEm) {
    public BigDecimal subtotal() {
        return precoUnitario.multiply(BigDecimal.valueOf(quantidade));
    }
}
