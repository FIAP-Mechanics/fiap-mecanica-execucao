package com.fiap.mecanica.execucao.exception;

public class EstoqueJaAtivoException extends ValidacaoException {
    public EstoqueJaAtivoException(String idInsumo) {
        super("O registro de estoque do insumo com ID " + idInsumo + " já se encontra ativo.");
    }
}
