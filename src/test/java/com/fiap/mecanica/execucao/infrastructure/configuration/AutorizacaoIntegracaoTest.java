package com.fiap.mecanica.execucao.infrastructure.configuration;

import com.fiap.mecanica.execucao.IntegracaoTest;
import com.fiap.mecanica.execucao.adapter.out.client.InternalServiceTokenProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AutorizacaoIntegracaoTest extends IntegracaoTest {

    private static final List<String> PAPEIS = List.of("ADMIN", "MECANICO", "ATENDENTE", "CLIENTE");

    @Autowired
    private InternalServiceTokenProvider tokenInterno;

    @ParameterizedTest
    @CsvSource({
            "GET,/execucoes,ADMIN MECANICO",
            "GET,/execucoes/x,ADMIN MECANICO ATENDENTE",
            "PATCH,/execucoes/x/diagnostico/iniciar,ADMIN MECANICO",
            "POST,/execucoes/x/diagnostico,ADMIN MECANICO",
            "PATCH,/execucoes/x/reparo/iniciar,ADMIN MECANICO",
            "POST,/execucoes/x/reparo/concluir,ADMIN MECANICO",
            "POST,/execucoes/x/reparo/falhar,ADMIN MECANICO",
            "POST,/estoque,ADMIN MECANICO ATENDENTE",
            "PUT,/estoque/x,ADMIN MECANICO ATENDENTE",
            "PATCH,/estoque/insumo/x,ADMIN MECANICO ATENDENTE",
            "DELETE,/estoque/x,ADMIN MECANICO ATENDENTE",
            "PUT,/estoque/x/reativar,ADMIN MECANICO ATENDENTE"
    })
    void deveRestringirCadaRotaAosPapeisPrevistos(String metodo, String rota, String permitidos) throws Exception {
        String corpo = """
                {"motivo":"m","quantidade":1,"insumo":{"nome":"a","precoUnitario":1}}""";
        if (rota.equals("/execucoes/x/diagnostico")) {
            corpo = "{}";
        }
        mockMvc.perform(request(HttpMethod.valueOf(metodo), rota).contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isUnauthorized());
        for (String papel : PAPEIS) {
            int codigo = chamar(request(HttpMethod.valueOf(metodo), rota), papel, corpo)
                    .andReturn().getResponse().getStatus();
            if (List.of(permitidos.split(" ")).contains(papel)) {
                assertThat(codigo).as(papel).isIn(200, 404);
            } else {
                assertThat(codigo).as(papel).isEqualTo(403);
            }
        }
    }

    @Test
    void consultaDeEstoqueDeveSerPublicaEAceitarOTokenInterno() throws Exception {
        String id = cadastrarInsumo("Óleo", "45.90", 10);

        mockMvc.perform(get("/estoque")).andExpect(status().isOk());
        mockMvc.perform(get("/estoque/" + id)).andExpect(status().isOk());
        String token = tokenInterno.obterAuthorizationHeader();
        assertThat(tokenInterno.obterAuthorizationHeader()).isEqualTo(token);
        mockMvc.perform(get("/estoque/" + id).header("Authorization", token)).andExpect(status().isOk());
        mockMvc.perform(get("/execucoes").header("Authorization", token)).andExpect(status().isOk());
        mockMvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    void deveRejeitarSecretJwtFraca() {
        SecurityConfiguration config = new SecurityConfiguration();

        for (String secret : List.of("curta", " ".repeat(40))) {
            assertThatThrownBy(() -> config.jwtEncoder(secret)).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
