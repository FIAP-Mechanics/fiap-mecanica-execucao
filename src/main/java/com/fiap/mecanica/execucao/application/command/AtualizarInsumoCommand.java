package com.fiap.mecanica.execucao.application.command;

import lombok.Builder;

import java.math.BigDecimal;

@Builder
public record AtualizarInsumoCommand(
        String nome,
        BigDecimal precoUnitario
) {
}
