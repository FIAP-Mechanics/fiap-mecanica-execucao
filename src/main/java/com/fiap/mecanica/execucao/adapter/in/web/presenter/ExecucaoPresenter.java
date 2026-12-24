package com.fiap.mecanica.execucao.adapter.in.web.presenter;

import com.fiap.mecanica.execucao.adapter.in.web.request.RegistrarDiagnosticoRequest;
import com.fiap.mecanica.execucao.adapter.in.web.response.ExecucaoDto;
import com.fiap.mecanica.execucao.application.command.QuantidadeInsumoCommand;
import com.fiap.mecanica.execucao.application.command.QuantidadeServicoCommand;
import com.fiap.mecanica.execucao.domain.Execucao;

import java.util.List;

public class ExecucaoPresenter {

    private ExecucaoPresenter() {
        /* This utility class should not be instantiated */
    }

    public static ExecucaoDto toDto(Execucao execucao) {
        return new ExecucaoDto(execucao.getOsId(), execucao.getSituacao(), execucao.getVeiculoId(),
                execucao.getRelatoCliente(), execucao.getObservacoes(), execucao.getServicos(), execucao.getInsumos(),
                execucao.getMotivoFalha(), execucao.getMotivoCancelamento(), execucao.getAbertaEm());
    }

    public static List<QuantidadeServicoCommand> toServicoCommands(List<RegistrarDiagnosticoRequest.ServicoQuantidade> servicos) {
        return servicos == null ? List.of() : servicos.stream()
                .map(item -> new QuantidadeServicoCommand(item.servico(), item.quantidade()))
                .toList();
    }

    public static List<QuantidadeInsumoCommand> toInsumoCommands(List<RegistrarDiagnosticoRequest.InsumoQuantidade> insumos) {
        return insumos == null ? List.of() : insumos.stream()
                .map(item -> new QuantidadeInsumoCommand(item.insumo(), item.quantidade()))
                .toList();
    }
}
