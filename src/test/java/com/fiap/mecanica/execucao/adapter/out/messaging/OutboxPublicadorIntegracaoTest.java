package com.fiap.mecanica.execucao.adapter.out.messaging;

import com.fiap.mecanica.execucao.IntegracaoTest;
import com.fiap.mecanica.execucao.application.port.out.EventoGateway;
import com.fiap.mecanica.execucao.application.port.out.TransacaoGateway;
import com.fiap.mecanica.execucao.domain.Evento;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

class OutboxPublicadorIntegracaoTest extends IntegracaoTest {

    @Autowired
    private EventoGateway eventoGateway;
    @Autowired
    private TransacaoGateway transacaoGateway;
    @Autowired
    private AmqpAdmin amqpAdmin;

    @AfterEach
    void liberarTrava() {
        mongoTemplate.remove(new Query(), "outbox_trava");
    }

    @Test
    void deveManterPendenteOEventoSemFilaDeDestinoEPublicarDepois() {
        reterTrava();
        amqpAdmin.declareExchange(new TopicExchange("sem.fila"));
        String osId = novaOs();
        publicarEvento(osId, 1);

        publicador("sem.fila", rabbitTemplate).publicarPendentes();
        assertThat(pendentes(osId)).isEqualTo(1);

        publicador("exchange.inexistente", rabbitTemplate).publicarPendentes();
        assertThat(pendentes(osId)).isEqualTo(1);

        publicador("mecanica.eventos", rabbitTemplate).publicarPendentes();
        assertThat(pendentes(osId)).isZero();
        esperarEvento(osId, "execucao.teste", 1);
    }

    @Test
    void deveManterPendenteOEventoQuandoOBrokerEstaFora() {
        reterTrava();
        String osId = novaOs();
        publicarEvento(osId, 1);

        publicador("mecanica.eventos", new RabbitTemplate(new CachingConnectionFactory("localhost", 1))).publicarPendentes();
        assertThat(pendentes(osId)).isEqualTo(1);

        publicador("mecanica.eventos", new RabbitTemplate() {
            @Override
            public void send(String exchange, String routingKey, Message message, CorrelationData correlationData) {
                Thread.currentThread().interrupt();
            }
        }).publicarPendentes();
        assertThat(Thread.interrupted()).isTrue();
        assertThat(pendentes(osId)).isEqualTo(1);
    }

    @Test
    void variasReplicasDevemPublicarCadaEventoUmaVezENaOrdem() {
        String osId = novaOs();
        reterTrava();
        IntStream.range(0, 40).forEach(i -> publicarEvento(osId, i));
        liberarTrava();

        List<CompletableFuture<Void>> replicas = IntStream.range(0, 3)
                .mapToObj(i -> CompletableFuture.runAsync(
                        new OutboxPublicador(mongoTemplate, rabbitTemplate, "mecanica.eventos")::publicarPendentes))
                .toList();
        replicas.forEach(CompletableFuture::join);

        esperarEvento(osId, "execucao.teste", 40);
        assertThat(caixa.corpos(osId, "execucao.teste")).extracting(corpo -> JsonPath.<Integer>read(corpo, "$.dados.n"))
                .containsExactlyElementsOf(IntStream.range(0, 40).boxed().toList());
    }

    @Test
    void naoDeveGravarOEventoQuandoATransacaoFalha() {
        String osId = novaOs();

        assertThatThrownBy(() -> transacaoGateway.executar(() -> {
            publicarEvento(osId, 1);
            throw new IllegalStateException("falha");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(mongoTemplate.count(Query.query(Criteria.where("corpo").regex(osId)), OutboxDocument.class)).isZero();
    }

    private void reterTrava() {
        await().atMost(Duration.ofSeconds(10)).until(() -> mongoTemplate.count(
                Query.query(Criteria.where("publicadaEm").is(null)), OutboxDocument.class) == 0);
        mongoTemplate.save(new org.bson.Document(Map.of("_id", "publicador", "dono", "teste",
                "expiraEm", Instant.now().plusSeconds(600))), "outbox_trava");
    }

    private OutboxPublicador publicador(String exchange, RabbitTemplate template) {
        OutboxPublicador publicador = new OutboxPublicador(mongoTemplate, template, exchange);
        ReflectionTestUtils.setField(publicador, "dono", "teste");
        return publicador;
    }

    private void publicarEvento(String osId, int n) {
        eventoGateway.publicar(new Evento(osId, "execucao.teste", Map.of("n", n)));
    }

    private long pendentes(String osId) {
        return mongoTemplate.count(Query.query(Criteria.where("corpo").regex(osId).and("publicadaEm").is(null)),
                OutboxDocument.class);
    }
}
