package com.fiap.mecanica.execucao.adapter.in.web.response;

import com.fiap.mecanica.execucao.domain.ItemInsumo;
import com.fiap.mecanica.execucao.domain.ItemServico;
import com.fiap.mecanica.execucao.domain.SituacaoExecucao;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;

@Schema(description = "Execução de uma ordem de serviço")
public record ExecucaoDto(
        @Schema(description = "ID da ordem de serviço", example = "550e8400-e29b-41d4-a716-446655440000") String osId,
        @Schema(description = "Situação na fila") SituacaoExecucao situacao,
        @Schema(description = "ID do veículo", example = "1") Long veiculoId,
        @Schema(description = "Relato do cliente") String relatoCliente,
        @Schema(description = "Observações do diagnóstico") String observacoes,
        @Schema(description = "Serviços da ordem") List<ItemServico> servicos,
        @Schema(description = "Insumos da ordem") List<ItemInsumo> insumos,
        @Schema(description = "Motivo da falha no reparo") String motivoFalha,
        @Schema(description = "Motivo do cancelamento") String motivoCancelamento,
        @Schema(description = "Momento de chegada à fila") Instant abertaEm
) {
}
