package com.fiap.mecanica.execucao.exception;

public class ServicoInativoException extends ValidacaoException {
    public ServicoInativoException(Long id) {
        super("O serviço com ID " + id + " não pode ser usado porque está inativo.");
    }
}
