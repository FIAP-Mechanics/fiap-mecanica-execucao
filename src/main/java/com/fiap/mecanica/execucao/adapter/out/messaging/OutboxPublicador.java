package com.fiap.mecanica.execucao.adapter.out.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
public class OutboxPublicador {

    private static final Logger LOGGER = LoggerFactory.getLogger(OutboxPublicador.class);
    private static final String COLECAO_TRAVA = "outbox_trava";
    private static final Duration VALIDADE_TRAVA = Duration.ofSeconds(30);
    private static final long ESPERA_CONFIRMACAO_SEGUNDOS = 5;

    private final String dono = UUID.randomUUID().toString();
    private final MongoTemplate mongoTemplate;
    private final RabbitTemplate rabbitTemplate;
    private final String exchange;

    public OutboxPublicador(MongoTemplate mongoTemplate, RabbitTemplate rabbitTemplate,
                            @Value("${app.mensageria.exchange-eventos}") String exchange) {
        this.mongoTemplate = mongoTemplate;
        this.rabbitTemplate = rabbitTemplate;
        this.exchange = exchange;
    }

    @Scheduled(fixedDelayString = "${app.outbox.intervalo}")
    public void publicarPendentes() {
        while (obterTrava()) {
            OutboxDocument mensagem = proximaPendente();
            if (mensagem == null || !publicar(mensagem)) {
                return;
            }
            mongoTemplate.updateFirst(Query.query(Criteria.where("_id").is(mensagem.id())),
                    Update.update("publicadaEm", Instant.now()), OutboxDocument.class);
        }
    }

    private boolean obterTrava() {
        Instant agora = Instant.now();
        Query livreOuMinha = Query.query(Criteria.where("_id").is("publicador")
                .orOperator(Criteria.where("dono").is(dono), Criteria.where("expiraEm").lt(agora)));
        try {
            mongoTemplate.findAndModify(livreOuMinha,
                    Update.update("dono", dono).set("expiraEm", agora.plus(VALIDADE_TRAVA)),
                    FindAndModifyOptions.options().upsert(true), org.bson.Document.class, COLECAO_TRAVA);
            return true;
        } catch (DuplicateKeyException ex) {
            return false;
        }
    }

    private OutboxDocument proximaPendente() {
        return mongoTemplate.findOne(Query.query(Criteria.where("publicadaEm").is(null))
                .with(Sort.by("criadaEm", "_id")), OutboxDocument.class);
    }

    private boolean publicar(OutboxDocument mensagem) {
        CorrelationData confirmacao = new CorrelationData(mensagem.id());
        try {
            rabbitTemplate.send(exchange, mensagem.tipo(), toMessage(mensagem), confirmacao);
            boolean confirmada = confirmacao.getFuture().get(ESPERA_CONFIRMACAO_SEGUNDOS, TimeUnit.SECONDS).ack();
            if (confirmada && confirmacao.getReturned() == null) {
                return true;
            }
            LOGGER.warn("Evento {} sem fila de destino ou recusado pelo broker; nova tentativa no próximo ciclo", mensagem.id());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (AmqpException | ExecutionException | TimeoutException ex) {
            LOGGER.warn("Falha ao publicar o evento {}; nova tentativa no próximo ciclo", mensagem.id(), ex);
        }
        return false;
    }

    private Message toMessage(OutboxDocument mensagem) {
        MessageProperties propriedades = new MessageProperties();
        propriedades.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        propriedades.setContentEncoding(StandardCharsets.UTF_8.name());
        propriedades.setMessageId(mensagem.id());
        if (mensagem.traceparent() != null) {
            propriedades.setHeader(OutboxEventoGateway.TRACEPARENT, mensagem.traceparent());
        }
        if (mensagem.requestId() != null) {
            propriedades.setHeader("X-Request-ID", mensagem.requestId());
        }
        return new Message(mensagem.corpo().getBytes(StandardCharsets.UTF_8), propriedades);
    }
}
