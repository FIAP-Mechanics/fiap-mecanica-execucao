package com.fiap.mecanica.execucao.adapter.in.messaging;

import com.fiap.mecanica.execucao.application.command.AbrirExecucaoCommand;
import com.fiap.mecanica.execucao.application.port.in.ComandoExecucaoUseCase;
import lombok.AllArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@AllArgsConstructor
@Component
public class ComandoExecucaoListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(ComandoExecucaoListener.class);
    private static final String HEADER_REQUEST_ID = "X-Request-ID";
    private static final String MDC_REQUEST_ID = "request_id";
    private static final String MDC_OS_ID = "osId";

    private final ComandoExecucaoUseCase comandoExecucaoUseCase;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = "${app.mensageria.fila-comandos}")
    public void receber(Message mensagem) {
        ComandoRecebido comando = ler(mensagem);
        Object requestId = mensagem.getMessageProperties().getHeader(HEADER_REQUEST_ID);
        MDC.put(MDC_REQUEST_ID, requestId != null ? requestId.toString() : comando.id());
        MDC.put(MDC_OS_ID, comando.osId());
        try {
            LOGGER.info("Comando {} recebido", comando.tipo());
            executar(comando);
        } finally {
            MDC.remove(MDC_REQUEST_ID);
            MDC.remove(MDC_OS_ID);
        }
    }

    private void executar(ComandoRecebido comando) {
        switch (comando.tipo()) {
            case "execucao.abrir" -> comandoExecucaoUseCase.abrir(comando.id(), comando.osId(), lerDados(comando));
            case "execucao.reservar-insumos" -> comandoExecucaoUseCase.reservarInsumos(comando.id(), comando.osId());
            case "execucao.liberar-reparo" -> comandoExecucaoUseCase.liberarReparo(comando.id(), comando.osId());
            case "execucao.cancelar" -> comandoExecucaoUseCase.cancelar(comando.id(), comando.osId(), lerMotivo(comando));
            default -> throw new MensagemInvalidaException("Tipo de comando desconhecido: " + comando.tipo());
        }
    }

    private ComandoRecebido ler(Message mensagem) {
        try {
            ComandoRecebido comando = objectMapper.readValue(mensagem.getBody(), ComandoRecebido.class);
            if (comando == null) {
                throw new MensagemInvalidaException("Mensagem vazia.");
            }
            comando.validar();
            return comando;
        } catch (JacksonException ex) {
            throw new MensagemInvalidaException("Mensagem ilegível.", ex);
        }
    }

    private AbrirExecucaoCommand lerDados(ComandoRecebido comando) {
        if (comando.dados() == null || !comando.dados().isObject()) {
            throw new MensagemInvalidaException("Comando execucao.abrir sem dados.");
        }
        try {
            return objectMapper.treeToValue(comando.dados(), AbrirExecucaoCommand.class);
        } catch (JacksonException ex) {
            throw new MensagemInvalidaException("Dados de execucao.abrir inválidos.", ex);
        }
    }

    private String lerMotivo(ComandoRecebido comando) {
        JsonNode dados = comando.dados();
        return dados == null ? null : dados.path("motivo").asString(null);
    }
}
