package com.fiap.mecanica.execucao.application.port.out;

import com.fiap.mecanica.execucao.domain.Execucao;
import com.fiap.mecanica.execucao.domain.SituacaoExecucao;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ExecucaoGateway {

    Optional<Execucao> buscarPorOsId(String osId);

    List<Execucao> buscarPorSituacoesEmOrdemDeChegada(Collection<SituacaoExecucao> situacoes);

    Execucao salvar(Execucao execucao);
}
