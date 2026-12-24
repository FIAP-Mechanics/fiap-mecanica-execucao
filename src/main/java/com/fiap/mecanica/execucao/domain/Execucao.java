package com.fiap.mecanica.execucao.domain;

import com.fiap.mecanica.execucao.exception.TransicaoInvalidaException;
import com.fiap.mecanica.execucao.exception.ValidacaoException;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class Execucao {

    private final String osId;
    private final Long veiculoId;
    private final String relatoCliente;
    private final Instant abertaEm;

    private SituacaoExecucao situacao;
    private String observacoes;
    private boolean insumosReservados;
    private String motivoFalha;
    private String motivoCancelamento;

    @Builder.Default
    private final List<ItemServico> servicos = new ArrayList<>();

    @Builder.Default
    private final List<ItemInsumo> insumos = new ArrayList<>();

    @Builder.Default
    private List<InsumoFaltante> faltantes = new ArrayList<>();

    public boolean iniciarDiagnostico() {
        return transicionar(SituacaoExecucao.AGUARDANDO_DIAGNOSTICO, SituacaoExecucao.EM_DIAGNOSTICO);
    }

    public void exigirEmDiagnostico() {
        if (situacao != SituacaoExecucao.EM_DIAGNOSTICO) {
            throw new ValidacaoException("Apenas ordens em diagnóstico podem receber novos itens.");
        }
    }

    public void concluirDiagnostico(String observacoesDiagnostico) {
        exigirEmDiagnostico();
        observacoes = observacoesDiagnostico;
        situacao = SituacaoExecucao.AGUARDANDO_PAGAMENTO;
    }

    public void registrarReserva() {
        insumosReservados = true;
    }

    public void registrarFalta(List<InsumoFaltante> insumosFaltantes) {
        faltantes = insumosFaltantes;
    }

    public boolean aguardaReserva() {
        return situacao == SituacaoExecucao.AGUARDANDO_PAGAMENTO && !insumosReservados && faltantes.isEmpty();
    }

    public boolean podeLiberarReparo() {
        return situacao == SituacaoExecucao.AGUARDANDO_PAGAMENTO && insumosReservados;
    }

    public void liberarReparo() {
        situacao = SituacaoExecucao.AGUARDANDO_REPARO;
    }

    public boolean iniciarReparo() {
        return transicionar(SituacaoExecucao.AGUARDANDO_REPARO, SituacaoExecucao.EM_REPARO);
    }

    public boolean concluirReparo() {
        return transicionar(SituacaoExecucao.EM_REPARO, SituacaoExecucao.CONCLUIDA);
    }

    public void falharReparo(String motivo) {
        if (situacao != SituacaoExecucao.EM_REPARO) {
            throw new TransicaoInvalidaException(situacao, SituacaoExecucao.CANCELADA);
        }
        situacao = SituacaoExecucao.CANCELADA;
        insumosReservados = false;
        motivoFalha = motivo;
    }

    public boolean estaCancelada() {
        return situacao == SituacaoExecucao.CANCELADA;
    }

    public List<ItemInsumo> cancelar(String motivo) {
        List<ItemInsumo> devolvidos = insumosReservados ? insumosParaBaixa() : List.of();
        situacao = SituacaoExecucao.CANCELADA;
        insumosReservados = false;
        if (motivoCancelamento == null) {
            motivoCancelamento = motivo;
        }
        return devolvidos;
    }

    public List<ItemInsumo> insumosParaBaixa() {
        return insumos.stream().filter(item -> item.quantidade() > 0).toList();
    }

    public void adicionarServico(ItemServico novo) {
        for (int i = 0; i < servicos.size(); i++) {
            if (servicos.get(i).servicoId().equals(novo.servicoId())) {
                servicos.set(i, servicos.get(i).somar(novo.quantidade()));
                return;
            }
        }
        servicos.add(novo);
    }

    public void adicionarInsumo(ItemInsumo novo) {
        for (int i = 0; i < insumos.size(); i++) {
            if (insumos.get(i).insumoId().equals(novo.insumoId())) {
                insumos.set(i, insumos.get(i).somar(novo.quantidade()));
                return;
            }
        }
        insumos.add(novo);
    }

    private boolean transicionar(SituacaoExecucao origem, SituacaoExecucao destino) {
        if (situacao == destino) {
            return false;
        }
        if (situacao != origem) {
            throw new TransicaoInvalidaException(situacao, destino);
        }
        situacao = destino;
        return true;
    }
}
