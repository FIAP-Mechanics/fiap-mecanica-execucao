package com.fiap.mecanica.execucao.adapter.in.web.presenter;

import com.fiap.mecanica.execucao.adapter.in.web.request.AtualizarInsumoRequest;
import com.fiap.mecanica.execucao.adapter.in.web.request.CadastrarEstoqueRequest;
import com.fiap.mecanica.execucao.adapter.in.web.response.EstoqueDto;
import com.fiap.mecanica.execucao.adapter.in.web.response.InsumoDto;
import com.fiap.mecanica.execucao.application.command.AtualizarInsumoCommand;
import com.fiap.mecanica.execucao.domain.Estoque;
import com.fiap.mecanica.execucao.domain.Insumo;


public class EstoquePresenter {

    private EstoquePresenter() {
        /* This utility class should not be instantiated */
    }

    public static Estoque toEntity(CadastrarEstoqueRequest request) {
        Insumo insumo = Insumo.builder()
                .nome(request.insumo().nome())
                .precoUnitario(request.insumo().precoUnitario())
                .build();
        return Estoque.builder()
                .insumo(insumo)
                .quantidadeInsumo(request.quantidade())
                .build();
    }

    public static AtualizarInsumoCommand toCommand(AtualizarInsumoRequest request) {
        return AtualizarInsumoCommand.builder()
                .nome(request.nome())
                .precoUnitario(request.precoUnitario())
                .build();
    }

    public static EstoqueDto toDto(Estoque estoque) {
        Insumo insumo = estoque.getInsumo();
        return EstoqueDto.builder()
                .insumo(InsumoDto.builder()
                        .id(insumo.getId())
                        .nome(insumo.getNome())
                        .precoUnitario(insumo.getPrecoUnitario())
                        .build())
                .quantidadeInsumo(estoque.getQuantidadeInsumo())
                .build();
    }
}
