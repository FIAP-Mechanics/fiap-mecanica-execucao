package com.fiap.mecanica.execucao.application.port.in;

import com.fiap.mecanica.execucao.application.command.QuantidadeInsumoCommand;
import com.fiap.mecanica.execucao.application.command.QuantidadeServicoCommand;
import com.fiap.mecanica.execucao.domain.Execucao;
import com.fiap.mecanica.execucao.domain.SituacaoExecucao;

import java.util.List;

public interface ExecucaoUseCase {

    List<Execucao> listarFila(SituacaoExecucao situacao);

    Execucao buscarPorOsId(String osId);

    Execucao iniciarDiagnostico(String osId);

    Execucao concluirDiagnostico(String osId, List<QuantidadeServicoCommand> servicos,
                                 List<QuantidadeInsumoCommand> insumos, String observacoes);

    Execucao iniciarReparo(String osId);

    Execucao concluirReparo(String osId);

    Execucao falharReparo(String osId, String motivo);
}
