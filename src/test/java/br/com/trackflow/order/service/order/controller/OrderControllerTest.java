
package br.com.trackflow.order.service.order.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import br.com.trackflow.order.service.address.entity.Address;
import br.com.trackflow.order.service.config.SecurityConfig;
import br.com.trackflow.order.service.customer.entity.Customer;
import br.com.trackflow.order.service.order.entity.Order;
import br.com.trackflow.order.service.order.enums.OrderStatus;
import br.com.trackflow.order.service.order.service.OrderService;
import br.com.trackflow.order.service.shared.exception.ResourceNotFoundException;
import br.com.trackflow.order.service.shared.exception.GlobalExceptionHandler;

import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;

@WebMvcTest(controllers = OrderController.class, properties = "app.security.jwt.secret=trackflow-test-secret-key-with-at-least-32-bytes")
@EnableWebSecurity
@Import({
        SecurityConfig.class,
        GlobalExceptionHandler.class
})
class OrderControllerTest {

    private static final Long OWNER_ID = 10L;
    private static final Long OTHER_USER_ID = 20L;

    private static final String BASE_URL = "/api/orders";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    private UUID orderId;
    private Order order;

    @BeforeEach
    void setUp() {

        orderId = UUID.randomUUID();

        order = mock(Order.class);

        Customer customer = mock(Customer.class);
        Address originAddress = mock(Address.class);
        Address destinationAddress = mock(Address.class);

        when(order.getId()).thenReturn(orderId);
        when(order.getTrackingCode()).thenReturn("TF-TEST-0001");
        when(order.getCustomer()).thenReturn(customer);
        when(order.getOriginAddress()).thenReturn(originAddress);
        when(order.getDestinationAddress()).thenReturn(destinationAddress);
        when(order.getCreatedBy()).thenReturn(OWNER_ID);
        when(order.getStatus()).thenReturn(OrderStatus.COLLECTED);
        when(order.getDescription()).thenReturn("Pedido de teste");
        when(order.getCreatedAt()).thenReturn(Instant.now());
        when(order.getUpdatedAt()).thenReturn(Instant.now());

        when(customer.getId()).thenReturn(UUID.randomUUID());
        when(originAddress.getId()).thenReturn(UUID.randomUUID());
        when(destinationAddress.getId()).thenReturn(UUID.randomUUID());
    }

    @Test
    void shouldReturnUnauthorizedWhenRequestHasNoJwt() throws Exception {

        mockMvc.perform(get(BASE_URL + "/" + orderId))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void shouldReturnOrderWhenAuthenticatedUserIsOwner() throws Exception {

        when(orderService.findById(orderId, OWNER_ID))
                .thenReturn(order);

        mockMvc.perform(get(BASE_URL + "/" + orderId)
                .with(jwt().jwt(token -> token.claim("userId", OWNER_ID))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(orderId.toString()))
                .andExpect(jsonPath("$.createdBy").value(OWNER_ID))
                .andExpect(jsonPath("$.trackingCode").value("TF-TEST-0001"));

        verify(orderService).findById(orderId, OWNER_ID);
    }

    @Test
    void shouldReturnNotFoundWhenAnotherUserTriesToAccessOrder() throws Exception {

        when(orderService.findById(orderId, OTHER_USER_ID))
                .thenThrow(new ResourceNotFoundException("Pedido não encontrado."));

        mockMvc.perform(get(BASE_URL + "/" + orderId)
                .with(jwt().jwt(token -> token.claim("userId", OTHER_USER_ID))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Pedido não encontrado."));

        verify(orderService).findById(orderId, OTHER_USER_ID);
    }

    @Test
    void shouldReturnNotFoundWhenAnotherUserTriesToChangeOrderStatus() throws Exception {

        when(orderService.changeStatus(
                eq(orderId),
                eq(OTHER_USER_ID),
                eq(OrderStatus.COLLECTED),
                eq("Atualização de teste"),
                eq("São Paulo")))
                .thenThrow(new ResourceNotFoundException("Pedido não encontrado."));

        String requestBody = """
                                {
                    "status": "COLLECTED",
                    "description": "Atualização de teste",
                    "location": "São Paulo"
                }
                                """;

        mockMvc.perform(patch(BASE_URL + "/" + orderId + "/status")
                .with(jwt().jwt(token -> token.claim("userId", OTHER_USER_ID)))
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Pedido não encontrado."));

        verify(orderService).changeStatus(
                orderId,
                OTHER_USER_ID,
                OrderStatus.COLLECTED,
                "Atualização de teste",
                "São Paulo");
    }

    @Test
    void shouldReturnNotFoundWhenAnotherUserTriesToAccessOrderHistory() throws Exception {

        when(orderService.findStatusHistory(
                eq(orderId),
                eq(OTHER_USER_ID),
                org.mockito.ArgumentMatchers.any()))
                .thenThrow(new ResourceNotFoundException("Pedido não encontrado."));

        mockMvc.perform(get(BASE_URL + "/" + orderId + "/history")
                .with(jwt().jwt(token -> token.claim("userId", OTHER_USER_ID))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Pedido não encontrado."));

        verify(orderService).findStatusHistory(
                eq(orderId),
                eq(OTHER_USER_ID),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void shouldReturnForbiddenWhenJwtDoesNotContainUserId() throws Exception {

        mockMvc.perform(get(BASE_URL + "/" + orderId)
                .with(jwt()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value("Acesso negado."));
    }

    @Test
    void shouldReturnForbiddenWhenUserIdIsNotNumeric() throws Exception {

        mockMvc.perform(get(BASE_URL + "/" + orderId)
                .with(jwt().jwt(token -> token.claim("userId", "invalid"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReturnForbiddenWhenUserIdIsDecimal() throws Exception {

        mockMvc.perform(get(BASE_URL + "/" + orderId)
                .with(jwt().jwt(token -> token.claim(
                        "userId",
                        new BigDecimal("10.5")))))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReturnForbiddenWhenUserIdIsNegative() throws Exception {

        mockMvc.perform(get(BASE_URL + "/" + orderId)
                .with(jwt().jwt(token -> token.claim("userId", -10L))))
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldReturnForbiddenWhenUserIdIsZero() throws Exception {

        mockMvc.perform(get(BASE_URL + "/" + orderId)
                .with(jwt().jwt(token -> token.claim("userId", 0L))))
                .andExpect(status().isForbidden());
    }
}
