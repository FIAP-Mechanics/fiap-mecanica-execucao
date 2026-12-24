package com.fiap.mecanica.execucao.infrastructure.configuration;

import com.fiap.mecanica.execucao.adapter.in.messaging.MensagemInvalidaException;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.amqp.autoconfigure.RabbitListenerRetrySettingsCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MensageriaConfiguration {

    @Bean
    public TopicExchange exchangeComandos(@Value("${app.mensageria.exchange-comandos}") String nome) {
        return new TopicExchange(nome);
    }

    @Bean
    public TopicExchange exchangeEventos(@Value("${app.mensageria.exchange-eventos}") String nome) {
        return new TopicExchange(nome);
    }

    @Bean
    public Queue filaComandos(@Value("${app.mensageria.fila-comandos}") String nome) {
        return QueueBuilder.durable(nome).deadLetterExchange("").deadLetterRoutingKey(nome + ".dlq").build();
    }

    @Bean
    public Queue filaComandosDlq(@Value("${app.mensageria.fila-comandos}") String nome) {
        return QueueBuilder.durable(nome + ".dlq").build();
    }

    @Bean
    public Binding bindingComandos(Queue filaComandos, TopicExchange exchangeComandos) {
        return BindingBuilder.bind(filaComandos).to(exchangeComandos).with("execucao.#");
    }

    @Bean
    public RabbitListenerRetrySettingsCustomizer mensagemInvalidaVaiDiretoParaDlq() {
        return settings -> settings.setExceptionPredicate(erro -> !(erro instanceof MensagemInvalidaException)
                && !(erro.getCause() instanceof MensagemInvalidaException));
    }
}
