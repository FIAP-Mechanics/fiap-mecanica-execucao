package com.fiap.mecanica.execucao.application.port.out;

import com.fiap.mecanica.execucao.domain.Estoque;

import java.util.List;
import java.util.Optional;

public interface EstoqueGateway {

    List<Estoque> buscarTodosAtivos();

    Optional<Estoque> buscarPorIdInsumo(String idInsumo);

    Estoque salvar(Estoque estoque);
}
