package com.fiap.mecanica.execucao.adapter.in.web.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.List;

@Schema(description = "Serviços e insumos identificados no diagnóstico")
public record RegistrarDiagnosticoRequest(
        @Schema(description = "Lista de serviços a serem adicionados")
        List<@NotNull(message = "O serviço é obrigatório") @Valid ServicoQuantidade> servicos,

        @Schema(description = "Lista de insumos a serem adicionados")
        List<@NotNull(message = "O insumo é obrigatório") @Valid InsumoQuantidade> insumos,

        @Schema(description = "Observações do mecânico durante o diagnóstico", example = "Identificado vazamento de óleo na junta do cabeçote")
        String observacoes
) {
    @Schema(description = "Dados de serviço com quantidade")
    public record ServicoQuantidade(
            @NotNull(message = "O ID do serviço é obrigatório")
            @Schema(description = "ID do serviço", example = "1")
            Long servico,

            @NotNull(message = "A quantidade é obrigatória")
            @PositiveOrZero(message = "A quantidade deve ser maior ou igual a zero")
            @Schema(description = "Quantidade do serviço", example = "2")
            Integer quantidade
    ) {
    }

    @Schema(description = "Dados de insumo com quantidade")
    public record InsumoQuantidade(
            @NotBlank(message = "O ID do insumo é obrigatório")
            @Schema(description = "ID do insumo", example = "6a4d2f0c8e1b5a3d7c9e0f12")
            String insumo,

            @NotNull(message = "A quantidade é obrigatória")
            @PositiveOrZero(message = "A quantidade deve ser maior ou igual a zero")
            @Schema(description = "Quantidade do insumo", example = "2")
            Integer quantidade
    ) {
    }
}
