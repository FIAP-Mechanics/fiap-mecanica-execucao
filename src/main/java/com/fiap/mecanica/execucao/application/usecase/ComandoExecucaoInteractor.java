package com.fiap.mecanica.execucao.application.usecase;

import com.fiap.mecanica.execucao.application.command.AbrirExecucaoCommand;
import com.fiap.mecanica.execucao.application.port.in.ComandoExecucaoUseCase;
import com.fiap.mecanica.execucao.application.port.out.EstoqueGateway;
import com.fiap.mecanica.execucao.application.port.out.EventoGateway;
import com.fiap.mecanica.execucao.application.port.out.ExecucaoGateway;
import com.fiap.mecanica.execucao.application.port.out.MensagemProcessadaGateway;
import com.fiap.mecanica.execucao.application.port.out.TransacaoGateway;
import com.fiap.mecanica.execucao.domain.Estoque;
import com.fiap.mecanica.execucao.domain.Evento;
import com.fiap.mecanica.execucao.domain.Execucao;
import com.fiap.mecanica.execucao.domain.InsumoFaltante;
import com.fiap.mecanica.execucao.domain.ItemInsumo;
import com.fiap.mecanica.execucao.domain.SituacaoExecucao;
import com.fiap.mecanica.execucao.exception.EstoqueNotFound;
import lombok.AllArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@AllArgsConstructor
public class ComandoExecucaoInteractor implements ComandoExecucaoUseCase {

    private static final Logger LOGGER = LoggerFactory.getLogger(ComandoExecucaoInteractor.class);

    private final ExecucaoGateway execucaoGateway;
    private final EstoqueGateway estoqueGateway;
    private final EventoGateway eventoGateway;
    private final MensagemProcessadaGateway mensagemProcessadaGateway;
    private final TransacaoGateway transacaoGateway;

    @Override
    public void abrir(String mensagemId, String osId, AbrirExecucaoCommand command) {
        processarUmaVez(mensagemId, () -> execucaoGateway.buscarPorOsId(osId).ifPresentOrElse(
                this::repetirAbertura, () -> criar(osId, command)));
    }

    @Override
    public void reservarInsumos(String mensagemId, String osId) {
        processarUmaVez(mensagemId, () -> buscarPara("reservar-insumos", osId).ifPresent(execucao -> {
            if (execucao.aguardaReserva()) {
                reservar(execucao);
                execucaoGateway.salvar(execucao);
            }
            if (execucao.isInsumosReservados()) {
                eventoGateway.publicar(Evento.insumosReservados(execucao));
            } else if (!execucao.getFaltantes().isEmpty() && !execucao.estaCancelada()) {
                eventoGateway.publicar(Evento.insumosInsuficientes(execucao));
            } else {
                descartar("reservar-insumos", execucao);
            }
        }));
    }

    @Override
    public void liberarReparo(String mensagemId, String osId) {
        processarUmaVez(mensagemId, () -> buscarPara("liberar-reparo", osId).ifPresent(execucao -> {
            if (execucao.podeLiberarReparo()) {
                execucao.liberarReparo();
                execucaoGateway.salvar(execucao);
            } else if (execucao.getSituacao() == SituacaoExecucao.CONCLUIDA) {
                eventoGateway.publicar(Evento.reparoConcluido(execucao));
            } else if (execucao.getMotivoFalha() != null) {
                eventoGateway.publicar(Evento.reparoFalhou(execucao));
            } else {
                descartar("liberar-reparo", execucao);
            }
        }));
    }

    @Override
    public void cancelar(String mensagemId, String osId, String motivo) {
        processarUmaVez(mensagemId, () -> {
            Execucao execucao = execucaoGateway.buscarPorOsId(osId)
                    .orElseGet(() -> Execucao.builder().osId(osId).abertaEm(Instant.now()).build());
            if (execucao.getSituacao() == SituacaoExecucao.CONCLUIDA) {
                descartar("cancelar", execucao);
                return;
            }
            execucao.cancelar(motivo).forEach(this::devolver);
            execucaoGateway.salvar(execucao);
            eventoGateway.publicar(Evento.cancelada(execucao));
        });
    }

    private void processarUmaVez(String mensagemId, Runnable efeito) {
        transacaoGateway.executar(() -> {
            if (mensagemProcessadaGateway.registrar(mensagemId)) {
                efeito.run();
            } else {
                LOGGER.info("Mensagem {} já processada; descartada", mensagemId);
            }
            return null;
        });
    }

    private void criar(String osId, AbrirExecucaoCommand command) {
        Execucao execucao = Execucao.builder()
                .osId(osId)
                .veiculoId(command.veiculoId())
                .relatoCliente(command.relatoCliente())
                .abertaEm(Instant.now())
                .situacao(SituacaoExecucao.AGUARDANDO_DIAGNOSTICO)
                .build();
        command.servicos().forEach(execucao::adicionarServico);
        command.insumos().forEach(execucao::adicionarInsumo);
        execucaoGateway.salvar(execucao);
    }

    private void repetirAbertura(Execucao execucao) {
        switch (execucao.getSituacao()) {
            case AGUARDANDO_DIAGNOSTICO, EM_DIAGNOSTICO, CANCELADA -> descartar("abrir", execucao);
            default -> eventoGateway.publicar(Evento.diagnosticoConcluido(execucao));
        }
    }

    private void reservar(Execucao execucao) {
        List<InsumoFaltante> faltantes = new ArrayList<>();
        List<Estoque> baixados = new ArrayList<>();
        for (ItemInsumo item : execucao.insumosParaBaixa()) {
            Optional<Estoque> estoque = estoqueGateway.buscarPorIdInsumo(item.insumoId()).filter(Estoque::isAtivo);
            long disponivel = estoque.map(Estoque::getQuantidadeInsumo).orElse(0L);
            if (disponivel < item.quantidade()) {
                faltantes.add(new InsumoFaltante(item.insumoId(), item.nome(), item.quantidade(), disponivel));
            } else {
                estoque.get().setQuantidadeInsumo(disponivel - item.quantidade());
                baixados.add(estoque.get());
            }
        }
        if (faltantes.isEmpty()) {
            baixados.forEach(estoqueGateway::salvar);
            execucao.registrarReserva();
        } else {
            execucao.registrarFalta(faltantes);
        }
    }

    private void devolver(ItemInsumo item) {
        Estoque estoque = estoqueGateway.buscarPorIdInsumo(item.insumoId())
                .orElseThrow(() -> new EstoqueNotFound(item.insumoId()));
        estoque.setQuantidadeInsumo(estoque.getQuantidadeInsumo() + item.quantidade());
        estoqueGateway.salvar(estoque);
    }

    private Optional<Execucao> buscarPara(String comando, String osId) {
        Optional<Execucao> execucao = execucaoGateway.buscarPorOsId(osId);
        if (execucao.isEmpty()) {
            LOGGER.warn("Comando {} descartado: ordem de serviço {} desconhecida", comando, osId);
        }
        return execucao;
    }

    private void descartar(String comando, Execucao execucao) {
        LOGGER.warn("Comando {} sem efeito na situação {}; descartado", comando, execucao.getSituacao());
    }
}
