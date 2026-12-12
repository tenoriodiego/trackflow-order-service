package br.com.trackflow.order.service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI trackFlowOpenAPI() {

        return new OpenAPI()
                .info(new Info()
                        .title("TrackFlow Order Service API")
                        .version("1.0.0")
                        .description("""
                                API REST responsável pelo gerenciamento
                                de pedidos da plataforma TrackFlow.

                                Funcionalidades:
                                - Cadastro e consulta de endereços.
                                - Criação e consulta de pedidos.
                                - Consulta por código de rastreamento.
                                - Atualização do status dos pedidos.
                                - Consulta do histórico de status.
                                """));
    }
}
