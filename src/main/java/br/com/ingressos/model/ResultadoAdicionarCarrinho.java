package br.com.ingressos.model;

import java.math.BigDecimal;
import java.time.Instant;

public record ResultadoAdicionarCarrinho(long reservaId, long tipoIngressoId,
                                        int quantidadeReservada, BigDecimal precoUnitario,
                                        BigDecimal subtotal, Instant expiraEm,
                                        BigDecimal totalCarrinho) { }
