package com.fiap.mecanica.execucao.adapter.in.web.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Falha que impede a conclusão do reparo")
public record FalharReparoRequest(
        @NotBlank(message = "O motivo é obrigatório")
        @Schema(description = "Motivo da falha", example = "Bloco do motor trincado")
        String motivo
) {
}
