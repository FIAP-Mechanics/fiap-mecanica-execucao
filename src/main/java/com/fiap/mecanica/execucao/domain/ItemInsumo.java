package com.fiap.mecanica.execucao.domain;

import com.fiap.mecanica.execucao.exception.ValidacaoException;

import java.math.BigDecimal;

public record ItemInsumo(String insumoId, String nome, BigDecimal precoUnitario, Long quantidade) {

    public ItemInsumo {
        if (insumoId == null || nome == null || precoUnitario == null || quantidade == null || quantidade < 0) {
            throw new ValidacaoException("Item de insumo inválido.");
        }
    }

    ItemInsumo somar(long adicional) {
        return new ItemInsumo(insumoId, nome, precoUnitario, quantidade + adicional);
    }
}
