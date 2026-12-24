package com.fiap.mecanica.execucao.domain;

import com.fiap.mecanica.execucao.exception.ValidacaoException;

import java.math.BigDecimal;

public record ItemServico(Long servicoId, String nome, BigDecimal valorUnitario, Long quantidade) {

    public ItemServico {
        if (servicoId == null || nome == null || valorUnitario == null || quantidade == null || quantidade < 0) {
            throw new ValidacaoException("Item de serviço inválido.");
        }
    }

    ItemServico somar(long adicional) {
        return new ItemServico(servicoId, nome, valorUnitario, quantidade + adicional);
    }
}
