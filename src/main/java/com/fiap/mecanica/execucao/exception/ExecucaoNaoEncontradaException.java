package com.fiap.mecanica.execucao.exception;

public class ExecucaoNaoEncontradaException extends EntidadeNaoEncontradaException {
    public ExecucaoNaoEncontradaException(String osId) {
        super("Execução não encontrada para a ordem de serviço com ID: " + osId);
    }
}
