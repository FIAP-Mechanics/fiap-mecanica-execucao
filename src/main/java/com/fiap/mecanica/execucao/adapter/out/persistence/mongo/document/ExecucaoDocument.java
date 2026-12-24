package com.fiap.mecanica.execucao.adapter.out.persistence.mongo.document;

import com.fiap.mecanica.execucao.domain.Execucao;
import com.fiap.mecanica.execucao.domain.InsumoFaltante;
import com.fiap.mecanica.execucao.domain.ItemInsumo;
import com.fiap.mecanica.execucao.domain.ItemServico;
import com.fiap.mecanica.execucao.domain.SituacaoExecucao;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Document("execucoes")
@CompoundIndex(name = "fila", def = "{'situacao': 1, 'abertaEm': 1}")
public record ExecucaoDocument(
        @Id String osId,
        Long veiculoId,
        String relatoCliente,
        Instant abertaEm,
        SituacaoExecucao situacao,
        String observacoes,
        boolean insumosReservados,
        String motivoFalha,
        String motivoCancelamento,
        List<ItemServico> servicos,
        List<ItemInsumo> insumos,
        List<InsumoFaltante> faltantes
) {
    public static ExecucaoDocument deDominio(Execucao execucao) {
        return new ExecucaoDocument(execucao.getOsId(), execucao.getVeiculoId(), execucao.getRelatoCliente(),
                execucao.getAbertaEm(), execucao.getSituacao(), execucao.getObservacoes(),
                execucao.isInsumosReservados(), execucao.getMotivoFalha(), execucao.getMotivoCancelamento(),
                execucao.getServicos(), execucao.getInsumos(), execucao.getFaltantes());
    }

    public Execucao paraDominio() {
        return new Execucao(osId, veiculoId, relatoCliente, abertaEm, situacao, observacoes, insumosReservados,
                motivoFalha, motivoCancelamento, new ArrayList<>(servicos), new ArrayList<>(insumos), faltantes);
    }
}
