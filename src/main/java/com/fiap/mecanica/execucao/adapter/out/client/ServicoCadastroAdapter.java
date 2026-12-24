package com.fiap.mecanica.execucao.adapter.out.client;

import com.fiap.mecanica.execucao.application.port.out.ServicoGateway;
import com.fiap.mecanica.execucao.exception.ServicoInativoException;
import com.fiap.mecanica.execucao.exception.ServicoNaoEncontradoException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

@Component
public class ServicoCadastroAdapter implements ServicoGateway {

    private final RestClient restClient;
    private final InternalServiceTokenProvider internalServiceTokenProvider;

    public ServicoCadastroAdapter(
            @Value("${clients.cadastro-service.base-url}") String baseUrl,
            InternalServiceTokenProvider internalServiceTokenProvider,
            RestClient.Builder restClientBuilder) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
        this.internalServiceTokenProvider = internalServiceTokenProvider;
    }

    @Override
    public ServicoCadastrado buscarServico(Long servicoId) {
        try {
            return restClient.get()
                    .uri("/servicos/{id}", servicoId)
                    .header(HttpHeaders.AUTHORIZATION, internalServiceTokenProvider.obterAuthorizationHeader())
                    .retrieve()
                    .body(ServicoCadastrado.class);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new ServicoNaoEncontradoException(servicoId);
        } catch (HttpClientErrorException.BadRequest ex) {
            throw new ServicoInativoException(servicoId);
        }
    }
}
