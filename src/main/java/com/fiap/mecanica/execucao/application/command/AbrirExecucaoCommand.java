package com.fiap.mecanica.execucao.application.command;

import com.fiap.mecanica.execucao.domain.ItemInsumo;
import com.fiap.mecanica.execucao.domain.ItemServico;

import java.util.List;

public record AbrirExecucaoCommand(
        Long veiculoId,
        String relatoCliente,
        List<ItemServico> servicos,
        List<ItemInsumo> insumos
) {
    public AbrirExecucaoCommand {
        servicos = servicos == null ? List.of() : List.copyOf(servicos);
        insumos = insumos == null ? List.of() : List.copyOf(insumos);
    }
}
