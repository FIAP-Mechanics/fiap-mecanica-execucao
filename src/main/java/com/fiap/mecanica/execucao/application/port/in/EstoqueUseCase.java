package com.fiap.mecanica.execucao.application.port.in;

import com.fiap.mecanica.execucao.application.command.AtualizarInsumoCommand;
import com.fiap.mecanica.execucao.domain.Estoque;

import java.util.List;

public interface EstoqueUseCase {

    List<Estoque> listarEstoque();

    Estoque buscarPorIdInsumo(String idInsumo);

    Estoque cadastrarEstoque(Estoque estoque);

    Estoque atualizarQuantidade(String idInsumo, Long quantidade);

    Estoque atualizarInsumo(String idInsumo, AtualizarInsumoCommand command);

    Estoque excluirEstoque(String idInsumo);

    Estoque reativarEstoque(String idInsumo);
}
