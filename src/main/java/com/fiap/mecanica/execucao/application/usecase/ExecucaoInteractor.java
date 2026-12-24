package com.fiap.mecanica.execucao.application.usecase;

import com.fiap.mecanica.execucao.application.command.QuantidadeInsumoCommand;
import com.fiap.mecanica.execucao.application.command.QuantidadeServicoCommand;
import com.fiap.mecanica.execucao.application.port.in.EstoqueUseCase;
import com.fiap.mecanica.execucao.application.port.in.ExecucaoUseCase;
import com.fiap.mecanica.execucao.application.port.out.EventoGateway;
import com.fiap.mecanica.execucao.application.port.out.ExecucaoGateway;
import com.fiap.mecanica.execucao.application.port.out.ServicoGateway;
import com.fiap.mecanica.execucao.application.port.out.TransacaoGateway;
import com.fiap.mecanica.execucao.domain.Evento;
import com.fiap.mecanica.execucao.domain.Execucao;
import com.fiap.mecanica.execucao.domain.Insumo;
import com.fiap.mecanica.execucao.domain.ItemInsumo;
import com.fiap.mecanica.execucao.domain.ItemServico;
import com.fiap.mecanica.execucao.domain.SituacaoExecucao;
import com.fiap.mecanica.execucao.exception.ExecucaoNaoEncontradaException;
import lombok.AllArgsConstructor;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

@AllArgsConstructor
public class ExecucaoInteractor implements ExecucaoUseCase {

    private static final Set<SituacaoExecucao> EM_ANDAMENTO = EnumSet.complementOf(
            EnumSet.of(SituacaoExecucao.CONCLUIDA, SituacaoExecucao.CANCELADA));

    private final ExecucaoGateway execucaoGateway;
    private final EstoqueUseCase estoqueUseCase;
    private final ServicoGateway servicoGateway;
    private final EventoGateway eventoGateway;
    private final TransacaoGateway transacaoGateway;

    @Override
    public List<Execucao> listarFila(SituacaoExecucao situacao) {
        return execucaoGateway.buscarPorSituacoesEmOrdemDeChegada(situacao == null ? EM_ANDAMENTO : Set.of(situacao));
    }

    @Override
    public Execucao buscarPorOsId(String osId) {
        return execucaoGateway.buscarPorOsId(osId).orElseThrow(() -> new ExecucaoNaoEncontradaException(osId));
    }

    @Override
    public Execucao iniciarDiagnostico(String osId) {
        return transicionar(osId, Execucao::iniciarDiagnostico, Evento::diagnosticoIniciado);
    }

    @Override
    public Execucao concluirDiagnostico(String osId, List<QuantidadeServicoCommand> servicos,
                                        List<QuantidadeInsumoCommand> insumos, String observacoes) {
        buscarPorOsId(osId).exigirEmDiagnostico();
        List<ItemServico> itensServico = servicos.stream().map(this::toItemServico).toList();

        return transacaoGateway.executar(() -> {
            Execucao execucao = buscarPorOsId(osId);
            itensServico.forEach(execucao::adicionarServico);
            insumos.stream().map(this::toItemInsumo).forEach(execucao::adicionarInsumo);
            execucao.concluirDiagnostico(observacoes);
            eventoGateway.publicar(Evento.diagnosticoConcluido(execucao));
            return execucaoGateway.salvar(execucao);
        });
    }

    @Override
    public Execucao iniciarReparo(String osId) {
        return transacaoGateway.executar(() -> {
            Execucao execucao = buscarPorOsId(osId);
            execucao.iniciarReparo();
            return execucaoGateway.salvar(execucao);
        });
    }

    @Override
    public Execucao concluirReparo(String osId) {
        return transicionar(osId, Execucao::concluirReparo, Evento::reparoConcluido);
    }

    @Override
    public Execucao falharReparo(String osId, String motivo) {
        return transicionar(osId, execucao -> {
            execucao.falharReparo(motivo);
            return true;
        }, Evento::reparoFalhou);
    }

    private Execucao transicionar(String osId, Predicate<Execucao> transicao, Function<Execucao, Evento> evento) {
        return transacaoGateway.executar(() -> {
            Execucao execucao = buscarPorOsId(osId);
            if (!transicao.test(execucao)) {
                return execucao;
            }
            eventoGateway.publicar(evento.apply(execucao));
            return execucaoGateway.salvar(execucao);
        });
    }

    private ItemServico toItemServico(QuantidadeServicoCommand command) {
        ServicoGateway.ServicoCadastrado servico = servicoGateway.buscarServico(command.servicoId());
        return new ItemServico(servico.id(), servico.nome(), servico.valor(), command.quantidade().longValue());
    }

    private ItemInsumo toItemInsumo(QuantidadeInsumoCommand command) {
        Insumo insumo = estoqueUseCase.buscarPorIdInsumo(command.insumoId()).getInsumo();
        return new ItemInsumo(insumo.getId(), insumo.getNome(), insumo.getPrecoUnitario(), command.quantidade().longValue());
    }
}
