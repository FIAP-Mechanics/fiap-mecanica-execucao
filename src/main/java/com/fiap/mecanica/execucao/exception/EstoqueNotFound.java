package com.fiap.mecanica.execucao.exception;

public class EstoqueNotFound extends EntidadeNaoEncontradaException {
    public EstoqueNotFound(String idInsumo) {
        super("Registro de estoque não encontrado para o insumo com ID: " + idInsumo);
    }
}
