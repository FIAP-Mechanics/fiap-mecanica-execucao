package com.fiap.mecanica.execucao.exception;

public class TransicaoInvalidaException extends ConflitoException {
    public TransicaoInvalidaException(Enum<?> atual, Enum<?> nova) {
        super("A execução não pode passar da situação %s para %s.".formatted(atual, nova));
    }
}
