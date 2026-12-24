package com.fiap.mecanica.execucao;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fiap.mecanica.execucao.adapter.in.messaging.ComandoExecucaoListener;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SagaExecucaoIntegracaoTest extends IntegracaoTest {

    @Test
    void devePercorrerOCaminhoFelizUnindoOsItensDaAberturaComOsDoDiagnostico() throws Exception {
        String oleo = cadastrarInsumo("Óleo", "45.90", 10);
        String filtro = cadastrarInsumo("Filtro", "20.00", 3);
        String osId = novaOs();
        enviarEEsperar("execucao.abrir", osId, """
                {"veiculoId":7,"relatoCliente":"Barulho",
                 "servicos":[{"servicoId":1,"nome":"Troca de óleo","valorUnitario":80.00,"quantidade":1}],
                 "insumos":[{"insumoId":"%s","nome":"Óleo antigo","precoUnitario":40.00,"quantidade":2}]}""".formatted(oleo));
        assertThat(situacao(osId)).isEqualTo("AGUARDANDO_DIAGNOSTICO");

        for (int i = 0; i < 2; i++) {
            chamar(patch("/execucoes/" + osId + "/diagnostico/iniciar"), "MECANICO", "").andExpect(status().isOk());
        }
        esperarEvento(osId, "execucao.diagnostico-iniciado", 1);
        chamar(post("/execucoes/" + osId + "/diagnostico"), "MECANICO", """
                {"servicos":[{"servico":1,"quantidade":2},{"servico":2,"quantidade":1}],
                 "insumos":[{"insumo":"%s","quantidade":3},{"insumo":"%s","quantidade":1}],
                 "observacoes":"Vazamento"}""".formatted(oleo, filtro))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.situacao").value("AGUARDANDO_PAGAMENTO"));

        String diagnostico = esperarEvento(osId, "execucao.diagnostico-concluido", 1);
        assertThat(JsonPath.<Integer>read(diagnostico, "$.versao")).isEqualTo(1);
        assertThat(JsonPath.<String>read(diagnostico, "$.ocorridoEm")).endsWith("Z");
        assertThat(JsonPath.<String>read(diagnostico, "$.dados.observacoes")).isEqualTo("Vazamento");
        assertThat(JsonPath.<List<Map<String, Object>>>read(diagnostico, "$.dados.servicos")).containsExactly(
                Map.of("servicoId", 1, "nome", "Troca de óleo", "valorUnitario", 80.0, "quantidade", 3),
                Map.of("servicoId", 2, "nome", "Serviço 2", "valorUnitario", 100.25, "quantidade", 1));
        assertThat(JsonPath.<List<Map<String, Object>>>read(diagnostico, "$.dados.insumos")).containsExactly(
                Map.of("insumoId", oleo, "nome", "Óleo antigo", "precoUnitario", 40.0, "quantidade", 5),
                Map.of("insumoId", filtro, "nome", "Filtro", "precoUnitario", 20.0, "quantidade", 1));

        enviar("execucao.reservar-insumos", osId, "{}");
        esperarEvento(osId, "execucao.insumos-reservados", 1);
        assertThat(quantidadeEmEstoque(oleo)).isEqualTo(5);
        assertThat(quantidadeEmEstoque(filtro)).isEqualTo(2);

        enviarEEsperar("execucao.liberar-reparo", osId, "{}");
        assertThat(situacao(osId)).isEqualTo("AGUARDANDO_REPARO");
        chamar(patch("/execucoes/" + osId + "/reparo/iniciar"), "MECANICO", "")
                .andExpect(status().isOk()).andExpect(jsonPath("$.situacao").value("EM_REPARO"));
        chamar(post("/execucoes/" + osId + "/reparo/concluir"), "MECANICO", "")
                .andExpect(status().isOk()).andExpect(jsonPath("$.situacao").value("CONCLUIDA"));
        esperarEvento(osId, "execucao.reparo-concluido", 1);

        enviar("execucao.abrir", osId, "{}");
        esperarEvento(osId, "execucao.diagnostico-concluido", 2);
        enviar("execucao.reservar-insumos", osId, "{}");
        esperarEvento(osId, "execucao.insumos-reservados", 2);
        enviar("execucao.liberar-reparo", osId, "{}");
        esperarEvento(osId, "execucao.reparo-concluido", 2);
        enviarEEsperar("execucao.cancelar", osId, "{\"motivo\":\"PAGAMENTO_EXPIRADO\"}");
        assertThat(situacao(osId)).isEqualTo("CONCLUIDA");
        assertThat(quantidadeEmEstoque(oleo)).isEqualTo(5);
    }

    @Test
    void deveInformarTodosOsFaltantesSemBaixarNadaERepetirOMesmoResultado() throws Exception {
        String suficiente = cadastrarInsumo("Óleo", "45.90", 10);
        String insuficiente = cadastrarInsumo("Filtro", "20.00", 1);
        String inativo = cadastrarInsumo("Correia", "30.00", 9);
        chamar(delete("/estoque/" + inativo), "ADMIN", "").andExpect(status().isOk());
        String osId = novaOs();
        diagnosticar(osId, "[%s,%s,%s,%s,%s]".formatted(item(suficiente, 2), item(insuficiente, 2), item(inativo, 1),
                item("inexistente", 1), item("quantidade-zero", 0)));

        enviar("execucao.reservar-insumos", osId, "{}");
        String evento = esperarEvento(osId, "execucao.insumos-insuficientes", 1);

        assertThat(JsonPath.<List<Map<String, Object>>>read(evento, "$.dados.faltantes")).containsExactly(
                Map.of("insumoId", insuficiente, "nome", "Item " + insuficiente, "solicitado", 2, "disponivel", 1),
                Map.of("insumoId", inativo, "nome", "Item " + inativo, "solicitado", 1, "disponivel", 0),
                Map.of("insumoId", "inexistente", "nome", "Item inexistente", "solicitado", 1, "disponivel", 0));
        assertThat(quantidadeEmEstoque(suficiente)).isEqualTo(10);
        assertThat(quantidadeEmEstoque(insuficiente)).isEqualTo(1);

        chamar(put("/estoque/" + insuficiente), "ADMIN", "{\"quantidade\":50}").andExpect(status().isOk());
        enviar("execucao.reservar-insumos", osId, "{}");
        String repetido = esperarEvento(osId, "execucao.insumos-insuficientes", 2);
        assertThat(JsonPath.<Object>read(repetido, "$.dados")).isEqualTo(JsonPath.<Object>read(evento, "$.dados"));

        enviarEEsperar("execucao.liberar-reparo", osId, "{}");
        assertThat(situacao(osId)).isEqualTo("AGUARDANDO_PAGAMENTO");
        enviar("execucao.cancelar", osId, "{\"motivo\":\"INSUMO_INSUFICIENTE\"}");
        esperarEvento(osId, "execucao.cancelada", 1);
        assertThat(quantidadeEmEstoque(suficiente)).isEqualTo(10);
    }

    @Test
    void deveDevolverAReservaUmaUnicaVezENaoReabrirAOsCancelada() throws Exception {
        String oleo = cadastrarInsumo("Óleo", "45.90", 10);
        String osId = novaOs();
        diagnosticar(osId, "[" + item(oleo, 4) + "]");
        enviar("execucao.reservar-insumos", osId, "{}");
        esperarEvento(osId, "execucao.insumos-reservados", 1);
        assertThat(quantidadeEmEstoque(oleo)).isEqualTo(6);
        chamar(delete("/estoque/" + oleo), "ADMIN", "").andExpect(status().isOk());

        String mensagemId = UUID.randomUUID().toString();
        enviarComId(mensagemId, "execucao.cancelar", osId, "{\"motivo\":\"ORCAMENTO_RECUSADO\"}");
        enviarComId(mensagemId, "execucao.cancelar", osId, "{\"motivo\":\"ORCAMENTO_RECUSADO\"}");
        enviar("execucao.cancelar", osId, "{\"motivo\":\"OUTRO\"}");
        esperarEvento(osId, "execucao.cancelada", 2);

        chamar(put("/estoque/" + oleo + "/reativar"), "ADMIN", "").andExpect(status().isOk());
        assertThat(quantidadeEmEstoque(oleo)).isEqualTo(10);
        for (String comando : List.of("abrir", "reservar-insumos", "liberar-reparo")) {
            enviarEEsperar("execucao." + comando, osId, "{}");
        }
        chamar(get("/execucoes/" + osId), "ATENDENTE", "")
                .andExpect(jsonPath("$.situacao").value("CANCELADA"))
                .andExpect(jsonPath("$.motivoCancelamento").value("ORCAMENTO_RECUSADO"));
        assertThat(quantidadeEmEstoque(oleo)).isEqualTo(10);
        assertThat(caixa.corpos(osId, "execucao.cancelada")).hasSize(2);
    }

    @Test
    void naoDeveDevolverInsumosDepoisDaFalhaNoReparo() throws Exception {
        String oleo = cadastrarInsumo("Óleo", "45.90", 10);
        String osId = novaOs();
        diagnosticar(osId, "[" + item(oleo, 4) + "]");
        enviarEEsperar("execucao.reservar-insumos", osId, "{}");
        enviarEEsperar("execucao.liberar-reparo", osId, "{}");
        chamar(post("/execucoes/" + osId + "/reparo/falhar"), "MECANICO", "{\"motivo\":\"Bloco trincado\"}")
                .andExpect(status().isConflict());
        chamar(patch("/execucoes/" + osId + "/reparo/iniciar"), "MECANICO", "").andExpect(status().isOk());
        chamar(post("/execucoes/" + osId + "/reparo/falhar"), "MECANICO", "{\"motivo\":\" \"}")
                .andExpect(status().isBadRequest());
        chamar(post("/execucoes/" + osId + "/reparo/falhar"), "MECANICO", "{\"motivo\":\"Bloco trincado\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.motivoFalha").value("Bloco trincado"));

        String evento = esperarEvento(osId, "execucao.reparo-falhou", 1);
        assertThat(JsonPath.<String>read(evento, "$.dados.motivo")).isEqualTo("Bloco trincado");
        enviar("execucao.liberar-reparo", osId, "{}");
        esperarEvento(osId, "execucao.reparo-falhou", 2);
        enviar("execucao.cancelar", osId, "{\"motivo\":\"FALHA_REPARO\"}");
        esperarEvento(osId, "execucao.cancelada", 1);
        assertThat(quantidadeEmEstoque(oleo)).isEqualTo(6);
    }

    @Test
    void deveCancelarOsDesconhecidaEIgnorarAberturaAtrasada() throws Exception {
        String osId = novaOs();
        enviarEEsperar("execucao.reservar-insumos", osId, "{}");
        enviarEEsperar("execucao.liberar-reparo", osId, "{}");
        enviar("execucao.cancelar", osId, "null");
        esperarEvento(osId, "execucao.cancelada", 1);

        enviarEEsperar("execucao.abrir", osId, "{\"veiculoId\":1}");

        assertThat(situacao(osId)).isEqualTo("CANCELADA");
        assertThat(caixa.mensagens(osId)).hasSize(1);
    }

    @Test
    void deveDescartarComandosForaDeOrdem() throws Exception {
        String osId = novaOs();
        enviarEEsperar("execucao.abrir", osId, "{\"veiculoId\":1}");
        for (String comando : List.of("abrir", "reservar-insumos", "liberar-reparo")) {
            enviarEEsperar("execucao." + comando, osId, "{}");
        }

        assertThat(situacao(osId)).isEqualTo("AGUARDANDO_DIAGNOSTICO");
        chamar(post("/execucoes/" + osId + "/diagnostico"), "MECANICO", "{}").andExpect(status().isBadRequest());
        chamar(patch("/execucoes/" + osId + "/reparo/iniciar"), "MECANICO", "").andExpect(status().isConflict());
        chamar(post("/execucoes/" + osId + "/reparo/concluir"), "MECANICO", "").andExpect(status().isConflict());
        assertThat(caixa.mensagens(osId)).isEmpty();
    }

    @Test
    void deveListarAFilaPorOrdemDeChegada() throws Exception {
        String primeira = novaOs();
        String segunda = novaOs();
        String cancelada = novaOs();
        enviarEEsperar("execucao.abrir", primeira, "{\"veiculoId\":1}");
        enviarEEsperar("execucao.abrir", segunda, "{\"veiculoId\":2}");
        enviarEEsperar("execucao.cancelar", cancelada, "{}");
        chamar(patch("/execucoes/" + primeira + "/diagnostico/iniciar"), "MECANICO", "").andExpect(status().isOk());

        chamar(get("/execucoes"), "MECANICO", "").andExpect(jsonPath("$[*].osId", contains(primeira, segunda)));
        chamar(get("/execucoes?situacao=AGUARDANDO_DIAGNOSTICO"), "MECANICO", "")
                .andExpect(jsonPath("$[*].osId", contains(segunda)));
        chamar(get("/execucoes?situacao=CANCELADA"), "MECANICO", "")
                .andExpect(jsonPath("$[*].osId", contains(cancelada)));
        chamar(get("/execucoes?situacao=INVALIDA"), "MECANICO", "").andExpect(status().isBadRequest());
    }

    @Test
    void naoDeveConcluirODiagnosticoComItemInvalido() throws Exception {
        String inativo = cadastrarInsumo("Correia", "30.00", 9);
        chamar(delete("/estoque/" + inativo), "ADMIN", "").andExpect(status().isOk());
        String osId = novaOs();
        enviarEEsperar("execucao.abrir", osId, "{\"veiculoId\":1}");
        chamar(patch("/execucoes/" + osId + "/diagnostico/iniciar"), "MECANICO", "").andExpect(status().isOk());
        Map<String, Integer> casos = Map.of(
                "{\"servicos\":[{\"servico\":404,\"quantidade\":1}]}", 404,
                "{\"servicos\":[{\"servico\":400,\"quantidade\":1}]}", 400,
                "{\"servicos\":[{\"servico\":1,\"quantidade\":-1}]}", 400,
                "{\"servicos\":[null]}", 400,
                "{\"insumos\":[{\"insumo\":\"nada\",\"quantidade\":1}]}", 404,
                "{\"insumos\":[{\"insumo\":\"" + inativo + "\",\"quantidade\":1}]}", 400,
                "{\"insumos\":[{\"quantidade\":1}]}", 400,
                "{", 400);

        for (var caso : casos.entrySet()) {
            chamar(post("/execucoes/" + osId + "/diagnostico"), "MECANICO", caso.getKey())
                    .andExpect(status().is(caso.getValue()));
        }

        assertThat(situacao(osId)).isEqualTo("EM_DIAGNOSTICO");
        chamar(get("/execucoes/desconhecida"), "MECANICO", "").andExpect(status().isNotFound());
    }

    @Test
    void deveEnviarMensagensInvalidasDiretoParaADlq() {
        String envelope = """
                {"id":"%s","tipo":"%s","versao":%s,"osId":"%s","dados":%s}""";
        List<String> invalidas = List.of(
                "isto não é json",
                "null",
                envelope.formatted("m1", "execucao.abrir", "2", "os", "{}"),
                envelope.formatted("m1", "execucao.abrir", "null", "os", "{}"),
                envelope.formatted("", "execucao.abrir", "1", "os", "{}"),
                envelope.formatted("m1", "execucao.abrir", "1", " ", "{}"),
                "{\"versao\":1}",
                "{\"id\":\"m1\",\"versao\":1}",
                "{\"id\":\"m1\",\"osId\":\"os\",\"versao\":1}",
                "{\"id\":\"m1\",\"osId\":\"os\",\"versao\":1,\"tipo\":\"execucao.abrir\"}",
                envelope.formatted("m1", "execucao.voar", "1", "os", "{}"),
                envelope.formatted("m1", "execucao.abrir", "1", "os", "null"),
                envelope.formatted("m1", "execucao.abrir", "1", "os", "{\"insumos\":[" + item("x", -1) + "]}"),
                envelope.formatted("m1", "execucao.abrir", "1", "os", "{\"insumos\":[{\"insumoId\":\"x\"}]}"),
                envelope.formatted("m1", "execucao.abrir", "1", "os", "{\"servicos\":[{\"servicoId\":1}]}"),
                envelope.formatted("m1", "execucao.abrir", "1", "os", "{\"insumos\":[null]}"));

        for (String corpo : invalidas) {
            enviarTexto(corpo, new MessageProperties());
            Message morta = rabbitTemplate.receive("execucao.comandos.dlq", 15000);
            assertThat(morta).as(corpo).isNotNull();
            assertThat(CaixaDeEventos.texto(morta)).isEqualTo(corpo);
        }
    }

    @Test
    void deveTentarCincoVezesAntesDeEnviarParaADlq() {
        String osId = novaOs();
        mongoTemplate.save(new org.bson.Document(Map.of("_id", osId, "situacao", "CORROMPIDA")), "execucoes");

        assertThat(recebimentosAteADlq("execucao.liberar-reparo", osId)).isEqualTo(5);
        assertThat(recebimentosAteADlq("execucao.desconhecido", osId)).isEqualTo(1);
    }

    private long recebimentosAteADlq(String tipo, String osId) {
        Logger logger = (Logger) LoggerFactory.getLogger(ComandoExecucaoListener.class);
        ListAppender<ILoggingEvent> registros = new ListAppender<>();
        registros.start();
        logger.addAppender(registros);
        try {
            enviar(tipo, osId, "{}");
            assertThat(rabbitTemplate.receive("execucao.comandos.dlq", 15000)).isNotNull();
        } finally {
            logger.detachAppender(registros);
        }
        assertThat(registros.list).allSatisfy(registro -> assertThat(registro.getMDCPropertyMap())
                .containsEntry("osId", osId).containsKey("request_id"));
        return registros.list.size();
    }

    @Test
    void deveContinuarOTraceEOIdentificadorDaRequisicao() {
        String osId = novaOs();
        MessageProperties propriedades = new MessageProperties();
        propriedades.setHeader("traceparent", "00-0af7651916cd43dd8448eb211c80319c-b7ad6b7169203331-01");
        propriedades.setHeader("X-Request-ID", "req-123");

        enviarTexto("""
                {"id":"%s","tipo":"execucao.cancelar","versao":1,"osId":"%s"}""".formatted(UUID.randomUUID(), osId), propriedades);
        esperarEvento(osId, "execucao.cancelada", 1);

        Message evento = caixa.mensagens(osId).getFirst();
        assertThat(evento.getMessageProperties().<String>getHeader("traceparent"))
                .startsWith("00-0af7651916cd43dd8448eb211c80319c-");
        assertThat(evento.getMessageProperties().<String>getHeader("X-Request-ID")).isEqualTo("req-123");
        assertThat(evento.getMessageProperties().getReceivedRoutingKey()).isEqualTo("execucao.cancelada");
        assertThat(evento.getMessageProperties().getMessageId())
                .isEqualTo(JsonPath.<String>read(CaixaDeEventos.texto(evento), "$.id"));
    }
}
