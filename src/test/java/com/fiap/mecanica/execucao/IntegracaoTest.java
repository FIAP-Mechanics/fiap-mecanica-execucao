package com.fiap.mecanica.execucao;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.mongodb.MongoDBContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IntegracaoTest.Configuracao.class)
public abstract class IntegracaoTest {

    private static final HttpServer CADASTRO = iniciarCadastro();

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected RabbitTemplate rabbitTemplate;
    @Autowired
    protected MongoTemplate mongoTemplate;
    @Autowired
    protected CaixaDeEventos caixa;

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry registry) {
        registry.add("clients.cadastro-service.base-url", () -> "http://localhost:" + CADASTRO.getAddress().getPort());
    }

    @BeforeEach
    void limparBanco() {
        for (String colecao : List.of("estoques", "execucoes")) {
            mongoTemplate.remove(new Query(), colecao);
        }
    }

    protected String novaOs() {
        return UUID.randomUUID().toString();
    }

    protected void enviar(String tipo, String osId, String dados) {
        enviarComId(UUID.randomUUID().toString(), tipo, osId, dados);
    }

    protected void enviarComId(String id, String tipo, String osId, String dados) {
        enviarTexto("""
                {"id":"%s","tipo":"%s","versao":1,"osId":"%s","ocorridoEm":"2026-12-24T14:30:00Z","novo":1,"dados":%s}"""
                .formatted(id, tipo, osId, dados), new MessageProperties());
    }

    protected void enviarTexto(String corpo, MessageProperties propriedades) {
        rabbitTemplate.send("mecanica.comandos", "execucao.teste",
                new Message(corpo.getBytes(StandardCharsets.UTF_8), propriedades));
    }

    protected String esperarEvento(String osId, String tipo, int ocorrencias) {
        await().atMost(Duration.ofSeconds(15)).until(() -> caixa.corpos(osId, tipo).size() == ocorrencias);
        return caixa.corpos(osId, tipo).getLast();
    }

    protected void esperarProcessamento(String mensagemId) {
        await().atMost(Duration.ofSeconds(15)).until(() -> mongoTemplate.exists(
                Query.query(org.springframework.data.mongodb.core.query.Criteria.where("_id").is(mensagemId)),
                "mensagens_processadas"));
    }

    protected void enviarEEsperar(String tipo, String osId, String dados) {
        String id = UUID.randomUUID().toString();
        enviarComId(id, tipo, osId, dados);
        esperarProcessamento(id);
    }

    protected ResultActions chamar(MockHttpServletRequestBuilder requisicao, String papel, String corpo) throws Exception {
        return mockMvc.perform(requisicao.with(jwt().authorities(() -> "ROLE_" + papel))
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    protected String cadastrarInsumo(String nome, String preco, long quantidade) throws Exception {
        String resposta = chamar(post("/estoque"), "ATENDENTE", """
                {"insumo":{"nome":"%s","precoUnitario":%s},"quantidade":%d}""".formatted(nome, preco, quantidade))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.insumo.id");
    }

    protected int quantidadeEmEstoque(String insumoId) throws Exception {
        return JsonPath.read(mockMvc.perform(get("/estoque/" + insumoId)).andReturn().getResponse().getContentAsString(),
                "$.quantidadeInsumo");
    }

    protected String situacao(String osId) throws Exception {
        return JsonPath.read(chamar(get("/execucoes/" + osId), "MECANICO", "").andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), "$.situacao");
    }

    protected void diagnosticar(String osId, String insumos) throws Exception {
        enviarEEsperar("execucao.abrir", osId, "{\"veiculoId\":7,\"relatoCliente\":\"Barulho\",\"insumos\":" + insumos + "}");
        chamar(patch("/execucoes/" + osId + "/diagnostico/iniciar"), "MECANICO", "").andExpect(status().isOk());
        chamar(post("/execucoes/" + osId + "/diagnostico"), "MECANICO", "{}").andExpect(status().isOk());
    }

    protected String item(String insumoId, long quantidade) {
        return """
                {"insumoId":"%s","nome":"Item %s","precoUnitario":10.50,"quantidade":%d}""".formatted(insumoId, insumoId, quantidade);
    }

    private static HttpServer iniciarCadastro() {
        try {
            HttpServer servidor = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            servidor.createContext("/servicos/", troca -> {
                String id = troca.getRequestURI().getPath().substring("/servicos/".length());
                boolean autenticado = troca.getRequestHeaders().getFirst("Authorization") != null;
                int codigo = !autenticado ? 401 : id.equals("404") ? 404 : id.equals("400") ? 400 : 200;
                byte[] corpo = """
                        {"id":%s,"nome":"Serviço %s","descricao":"d","valor":100.25}""".formatted(id, id)
                        .getBytes(StandardCharsets.UTF_8);
                troca.getResponseHeaders().add("Content-Type", "application/json");
                troca.sendResponseHeaders(codigo, corpo.length);
                troca.getResponseBody().write(corpo);
                troca.close();
            });
            servidor.start();
            return servidor;
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public static class CaixaDeEventos {

        private final List<Message> mensagens = new CopyOnWriteArrayList<>();

        @RabbitListener(queues = "atendimento.eventos")
        void receber(Message mensagem) {
            mensagens.add(mensagem);
        }

        public List<Message> mensagens(String osId) {
            return mensagens.stream().filter(m -> JsonPath.read(texto(m), "$.osId").equals(osId)).toList();
        }

        public List<String> corpos(String osId, String tipo) {
            return mensagens(osId).stream().map(CaixaDeEventos::texto)
                    .filter(corpo -> JsonPath.read(corpo, "$.tipo").equals(tipo)).toList();
        }

        public static String texto(Message mensagem) {
            return new String(mensagem.getBody(), StandardCharsets.UTF_8);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Configuracao {

        @Bean
        @ServiceConnection
        MongoDBContainer containerMongo() {
            return new MongoDBContainer("mongo:8.0").withReplicaSet();
        }

        @Bean
        @ServiceConnection
        RabbitMQContainer containerRabbit() {
            return new RabbitMQContainer("rabbitmq:4.1-management-alpine");
        }

        @Bean
        Queue filaAtendimento() {
            return new Queue("atendimento.eventos");
        }

        @Bean
        Binding bindingAtendimento(Queue filaAtendimento, TopicExchange exchangeEventos) {
            return BindingBuilder.bind(filaAtendimento).to(exchangeEventos).with("#");
        }

        @Bean
        CaixaDeEventos caixaDeEventos() {
            return new CaixaDeEventos();
        }
    }
}
