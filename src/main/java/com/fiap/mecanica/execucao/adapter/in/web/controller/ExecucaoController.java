package com.fiap.mecanica.execucao.adapter.in.web.controller;

import com.fiap.mecanica.execucao.adapter.in.web.presenter.ExecucaoPresenter;
import com.fiap.mecanica.execucao.adapter.in.web.request.FalharReparoRequest;
import com.fiap.mecanica.execucao.adapter.in.web.request.RegistrarDiagnosticoRequest;
import com.fiap.mecanica.execucao.adapter.in.web.response.ExecucaoDto;
import com.fiap.mecanica.execucao.application.port.in.ExecucaoUseCase;
import com.fiap.mecanica.execucao.domain.SituacaoExecucao;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.fiap.mecanica.execucao.adapter.in.web.presenter.ExecucaoPresenter.toDto;
import static com.fiap.mecanica.execucao.adapter.in.web.presenter.ExecucaoPresenter.toInsumoCommands;
import static com.fiap.mecanica.execucao.adapter.in.web.presenter.ExecucaoPresenter.toServicoCommands;

@AllArgsConstructor
@RestController
@RequestMapping("/execucoes")
@Tag(name = "Execuções", description = "Fila de execução, diagnóstico e reparo das ordens de serviço")
public class ExecucaoController {

    private final ExecucaoUseCase execucaoUseCase;

    @Operation(summary = "Listar a fila por ordem de chegada", description = "Sem o filtro, retorna todas as execuções em andamento")
    @Secured("ROLE_MECANICO")
    @GetMapping
    public List<ExecucaoDto> listar(@RequestParam(required = false) SituacaoExecucao situacao) {
        return execucaoUseCase.listarFila(situacao).stream().map(ExecucaoPresenter::toDto).toList();
    }

    @Operation(summary = "Buscar execução pelo ID da ordem de serviço")
    @Secured({"ROLE_MECANICO", "ROLE_ATENDENTE"})
    @GetMapping("/{osId}")
    public ExecucaoDto buscar(@PathVariable String osId) {
        return toDto(execucaoUseCase.buscarPorOsId(osId));
    }

    @Operation(summary = "Iniciar diagnóstico")
    @Secured("ROLE_MECANICO")
    @PatchMapping("/{osId}/diagnostico/iniciar")
    public ExecucaoDto iniciarDiagnostico(@PathVariable String osId) {
        return toDto(execucaoUseCase.iniciarDiagnostico(osId));
    }

    @Operation(summary = "Concluir diagnóstico", description = "Soma os serviços e insumos informados aos da abertura da ordem de serviço")
    @Secured("ROLE_MECANICO")
    @PostMapping("/{osId}/diagnostico")
    public ExecucaoDto concluirDiagnostico(@PathVariable String osId, @Valid @RequestBody RegistrarDiagnosticoRequest request) {
        return toDto(execucaoUseCase.concluirDiagnostico(osId, toServicoCommands(request.servicos()),
                toInsumoCommands(request.insumos()), request.observacoes()));
    }

    @Operation(summary = "Iniciar reparo")
    @Secured("ROLE_MECANICO")
    @PatchMapping("/{osId}/reparo/iniciar")
    public ExecucaoDto iniciarReparo(@PathVariable String osId) {
        return toDto(execucaoUseCase.iniciarReparo(osId));
    }

    @Operation(summary = "Concluir reparo")
    @Secured("ROLE_MECANICO")
    @PostMapping("/{osId}/reparo/concluir")
    public ExecucaoDto concluirReparo(@PathVariable String osId) {
        return toDto(execucaoUseCase.concluirReparo(osId));
    }

    @Operation(summary = "Registrar falha no reparo", description = "Encerra a execução sem devolver insumos e dispara o estorno")
    @Secured("ROLE_MECANICO")
    @PostMapping("/{osId}/reparo/falhar")
    public ExecucaoDto falharReparo(@PathVariable String osId, @Valid @RequestBody FalharReparoRequest request) {
        return toDto(execucaoUseCase.falharReparo(osId, request.motivo()));
    }
}
