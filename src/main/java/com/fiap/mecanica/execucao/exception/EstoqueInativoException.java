package com.fiap.mecanica.execucao.exception;

public class EstoqueInativoException extends ValidacaoException {
    public EstoqueInativoException(String idInsumo) {
        super("O registro de estoque do insumo com ID " + idInsumo + " encontra-se inativo");
    }
}
