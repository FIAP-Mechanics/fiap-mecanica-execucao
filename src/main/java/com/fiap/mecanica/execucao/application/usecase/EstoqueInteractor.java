package com.fiap.mecanica.execucao.application.usecase;

import com.fiap.mecanica.execucao.application.command.AtualizarInsumoCommand;
import com.fiap.mecanica.execucao.application.port.in.EstoqueUseCase;
import com.fiap.mecanica.execucao.application.port.out.EstoqueGateway;
import com.fiap.mecanica.execucao.application.port.out.TransacaoGateway;
import com.fiap.mecanica.execucao.domain.Estoque;
import com.fiap.mecanica.execucao.domain.Insumo;
import com.fiap.mecanica.execucao.exception.EstoqueInativoException;
import com.fiap.mecanica.execucao.exception.EstoqueJaAtivoException;
import com.fiap.mecanica.execucao.exception.EstoqueNotFound;

import java.util.List;
import java.util.function.Consumer;

public class EstoqueInteractor implements EstoqueUseCase {

    private final EstoqueGateway estoqueGateway;
    private final TransacaoGateway transacaoGateway;

    public EstoqueInteractor(EstoqueGateway estoqueGateway, TransacaoGateway transacaoGateway) {
        this.estoqueGateway = estoqueGateway;
        this.transacaoGateway = transacaoGateway;
    }

    @Override
    public Estoque cadastrarEstoque(Estoque estoque) {
        return estoqueGateway.salvar(estoque);
    }

    @Override
    public Estoque buscarPorIdInsumo(String idInsumo) {
        Estoque estoque = buscarRegistro(idInsumo);
        if (!estoque.isAtivo()) throw new EstoqueInativoException(idInsumo);
        return estoque;
    }

    @Override
    public List<Estoque> listarEstoque() {
        return estoqueGateway.buscarTodosAtivos();
    }

    @Override
    public Estoque atualizarQuantidade(String idInsumo, Long quantidade) {
        return transacaoGateway.executar(() -> {
            Estoque estoque = buscarPorIdInsumo(idInsumo);
            estoque.setQuantidadeInsumo(quantidade);
            return estoqueGateway.salvar(estoque);
        });
    }

    @Override
    public Estoque atualizarInsumo(String idInsumo, AtualizarInsumoCommand command) {
        return transacaoGateway.executar(() -> {
            Estoque estoque = buscarPorIdInsumo(idInsumo);
            Insumo insumo = estoque.getInsumo();
            atualizaSeExistente(command.nome(), insumo::setNome);
            atualizaSeExistente(command.precoUnitario(), insumo::setPrecoUnitario);
            return estoqueGateway.salvar(estoque);
        });
    }

    @Override
    public Estoque excluirEstoque(String idInsumo) {
        return transacaoGateway.executar(() -> {
            Estoque estoque = buscarPorIdInsumo(idInsumo);
            estoque.setAtivo(false);
            return estoqueGateway.salvar(estoque);
        });
    }

    @Override
    public Estoque reativarEstoque(String idInsumo) {
        return transacaoGateway.executar(() -> {
            Estoque estoque = buscarRegistro(idInsumo);
            if (estoque.isAtivo()) throw new EstoqueJaAtivoException(idInsumo);
            estoque.setAtivo(true);
            return estoqueGateway.salvar(estoque);
        });
    }

    private Estoque buscarRegistro(String idInsumo) {
        return estoqueGateway.buscarPorIdInsumo(idInsumo).orElseThrow(() -> new EstoqueNotFound(idInsumo));
    }

    private <T> void atualizaSeExistente(T valor, Consumer<T> setter) {
        if (valor != null) {
            setter.accept(valor);
        }
    }
}
