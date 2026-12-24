package com.fiap.mecanica.execucao.application.port.in;

import com.fiap.mecanica.execucao.application.command.AbrirExecucaoCommand;

public interface ComandoExecucaoUseCase {

    void abrir(String mensagemId, String osId, AbrirExecucaoCommand command);

    void reservarInsumos(String mensagemId, String osId);

    void liberarReparo(String mensagemId, String osId);

    void cancelar(String mensagemId, String osId, String motivo);
}
