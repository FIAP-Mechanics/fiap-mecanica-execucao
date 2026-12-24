package com.fiap.mecanica.execucao.adapter.in.web.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;

import java.math.BigDecimal;

@Builder
@Schema(description = "Dados do insumo")
public record InsumoDto(
        @Schema(description = "Identificador único do insumo", example = "6a4d2f0c8e1b5a3d7c9e0f12") String id,
        @Schema(description = "Nome do insumo", example = "Óleo") String nome,
        @Schema(description = "Preço unitário do insumo", example = "45.90") BigDecimal precoUnitario
) {
}
