package com.fiap.mecanica.execucao;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class EstoqueIntegracaoTest extends IntegracaoTest {

    @Test
    void deveManterOCicloDeVidaDoInsumo() throws Exception {
        String id = cadastrarInsumo("Óleo", "45.90", 10);
        String rota = "/estoque/" + id;

        chamar(put(rota), "ADMIN", "{\"quantidade\":15}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.quantidadeInsumo").value(15));
        chamar(patch("/estoque/insumo/" + id), "ADMIN", "{\"precoUnitario\":50.10}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.insumo.id").value(id))
                .andExpect(jsonPath("$.insumo.nome").value("Óleo"))
                .andExpect(jsonPath("$.insumo.precoUnitario").value(50.10));
        chamar(put(rota + "/reativar"), "ADMIN", "").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros[0].codigo").value("validacao"));
        chamar(delete(rota), "ADMIN", "").andExpect(status().isOk());
        chamar(get(rota), "ADMIN", "").andExpect(status().isBadRequest());
        chamar(put(rota), "ADMIN", "{\"quantidade\":1}").andExpect(status().isBadRequest());
        chamar(get("/estoque"), "ADMIN", "").andExpect(jsonPath("$").isEmpty());
        chamar(put(rota + "/reativar"), "ADMIN", "").andExpect(status().isOk());
        chamar(get("/estoque"), "ADMIN", "").andExpect(jsonPath("$[*].insumo.id", contains(id)));
    }

    @Test
    void deveResponderErrosNoFormatoPadrao() throws Exception {
        for (String corpo : List.of("{}", "{", "{\"insumo\":{\"nome\":\" \",\"precoUnitario\":1},\"quantidade\":1}",
                "{\"insumo\":{\"nome\":\"a\",\"precoUnitario\":1.234},\"quantidade\":1}",
                "{\"insumo\":{\"nome\":\"a\",\"precoUnitario\":1},\"quantidade\":-1}")) {
            chamar(post("/estoque"), "ADMIN", corpo).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.erros[0].codigo").value("validacao"));
        }
        chamar(get("/estoque/nada"), "ADMIN", "").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.erros[0].codigo").value("entidade-nao-encontrada"));
        chamar(post("/estoque/deduzir"), "ADMIN", "[]").andExpect(status().isMethodNotAllowed());
    }
}
