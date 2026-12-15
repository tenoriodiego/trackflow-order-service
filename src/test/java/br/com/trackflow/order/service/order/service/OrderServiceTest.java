
package br.com.trackflow.order.service.order.service;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.mockito.ArgumentMatchers.any;
import org.mockito.InjectMocks;
import org.mockito.Mock;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import br.com.trackflow.order.service.address.entity.Address;
import br.com.trackflow.order.service.address.repository.AddressRepository;
import br.com.trackflow.order.service.customer.entity.Customer;
import br.com.trackflow.order.service.customer.repository.CustomerRepository;
import br.com.trackflow.order.service.order.entity.Order;
import br.com.trackflow.order.service.order.enums.OrderStatus;
import br.com.trackflow.order.service.order.exception.InvalidOrderStatusTransitionException;
import br.com.trackflow.order.service.order.exception.TrackingCodeGenerationException;
import br.com.trackflow.order.service.order.repository.OrderRepository;
import br.com.trackflow.order.service.order.repository.OrderStatusHistoryRepository;
import br.com.trackflow.order.service.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

        private static final Long USER_A = 1L;
        private static final Long USER_B = 2L;

        @Mock
        private CustomerRepository customerRepository;

        @Mock
        private AddressRepository addressRepository;

        @Mock
        private OrderRepository orderRepository;

        @Mock
        private OrderStatusHistoryRepository orderStatusHistoryRepository;

        @Mock
        private TrackingCodeGenerator trackingCodeGenerator;

        @InjectMocks
        private OrderService orderService;

        @Test
        void shouldCreateOrderSuccessfully() {

                UUID customerId = UUID.randomUUID();
                UUID originAddressId = UUID.randomUUID();
                UUID destinationAddressId = UUID.randomUUID();

                Customer customer = createCustomer();
                Address originAddress = createAddress("Guarulhos");
                Address destinationAddress = createAddress("São Paulo");

                String trackingCode = "TF-ABC123DEF456";

                when(customerRepository.findById(customerId))
                                .thenReturn(Optional.of(customer));

                when(addressRepository.findById(originAddressId))
                                .thenReturn(Optional.of(originAddress));

                when(addressRepository.findById(destinationAddressId))
                                .thenReturn(Optional.of(destinationAddress));

                when(trackingCodeGenerator.generate())
                                .thenReturn(trackingCode);

                when(orderRepository.existsByTrackingCode(trackingCode))
                                .thenReturn(false);

                when(orderRepository.save(any(Order.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                Order order = orderService.createOrder(
                                customerId,
                                originAddressId,
                                destinationAddressId,
                                USER_A,
                                "Pedido de teste");

                assertEquals(trackingCode, order.getTrackingCode());
                assertEquals(customer, order.getCustomer());
                assertEquals(USER_A, order.getCreatedBy());
                assertEquals(OrderStatus.CREATED, order.getStatus());
                assertEquals(1, order.getStatusHistory().size());

                verify(orderRepository).save(any(Order.class));
        }

        @Test
        void shouldThrowExceptionWhenCustomerDoesNotExist() {

                UUID customerId = UUID.randomUUID();

                when(customerRepository.findById(customerId))
                                .thenReturn(Optional.empty());

                assertThrows(
                                ResourceNotFoundException.class,
                                () -> orderService.createOrder(
                                                customerId,
                                                UUID.randomUUID(),
                                                UUID.randomUUID(),
                                                USER_A,
                                                "Pedido de teste"));

                verify(addressRepository, never()).findById(any());
                verify(orderRepository, never()).save(any(Order.class));
        }

        @Test
        void shouldThrowExceptionWhenTrackingCodeCannotBeGenerated() {

                UUID customerId = UUID.randomUUID();
                UUID originAddressId = UUID.randomUUID();
                UUID destinationAddressId = UUID.randomUUID();

                when(customerRepository.findById(customerId))
                                .thenReturn(Optional.of(createCustomer()));

                when(addressRepository.findById(originAddressId))
                                .thenReturn(Optional.of(createAddress("Guarulhos")));

                when(addressRepository.findById(destinationAddressId))
                                .thenReturn(Optional.of(createAddress("São Paulo")));

                when(trackingCodeGenerator.generate())
                                .thenReturn("TF-ABC123DEF456");

                when(orderRepository.existsByTrackingCode("TF-ABC123DEF456"))
                                .thenReturn(true);

                assertThrows(
                                TrackingCodeGenerationException.class,
                                () -> orderService.createOrder(
                                                customerId,
                                                originAddressId,
                                                destinationAddressId,
                                                USER_A,
                                                "Pedido de teste"));

                verify(trackingCodeGenerator, times(5)).generate();
                verify(orderRepository, never()).save(any(Order.class));
        }

        @Test
        void shouldFindOrderByIdWhenUserIsOwner() {

                UUID orderId = UUID.randomUUID();
                Order order = createOrder(USER_A);

                when(orderRepository.findByIdAndCreatedBy(orderId, USER_A))
                                .thenReturn(Optional.of(order));

                Order result = orderService.findById(orderId, USER_A);

                assertEquals(order, result);

                verify(orderRepository).findByIdAndCreatedBy(orderId, USER_A);
        }

        @Test
        void shouldNotFindOrderByIdWhenUserIsNotOwner() {

                UUID orderId = UUID.randomUUID();

                when(orderRepository.findByIdAndCreatedBy(orderId, USER_B))
                                .thenReturn(Optional.empty());

                assertThrows(
                                ResourceNotFoundException.class,
                                () -> orderService.findById(orderId, USER_B));

                verify(orderRepository).findByIdAndCreatedBy(orderId, USER_B);
        }

        @Test
        void shouldFindOrderByTrackingCodeWhenUserIsOwner() {

                String trackingCode = "TF-ABC123DEF456";
                Order order = createOrder(USER_A);

                when(orderRepository.findByTrackingCodeAndCreatedBy(
                                trackingCode, USER_A))
                                .thenReturn(Optional.of(order));

                Order result = orderService.findByTrackingCode(
                                trackingCode, USER_A);

                assertEquals(order, result);
        }

        @Test
        void shouldNotFindOrderByTrackingCodeWhenUserIsNotOwner() {

                String trackingCode = "TF-ABC123DEF456";

                when(orderRepository.findByTrackingCodeAndCreatedBy(
                                trackingCode, USER_B))
                                .thenReturn(Optional.empty());

                assertThrows(
                                ResourceNotFoundException.class,
                                () -> orderService.findByTrackingCode(
                                                trackingCode, USER_B));

                verify(orderRepository).findByTrackingCodeAndCreatedBy(
                                trackingCode, USER_B);
        }

        @Test
        void shouldFindOrdersByCreatedBy() {

                Pageable pageable = PageRequest.of(0, 10);

                when(orderRepository.findByCreatedBy(USER_A, pageable))
                                .thenReturn(Page.empty(pageable));

                Page<Order> result = orderService.findByCreatedBy(
                                USER_A, pageable);

                assertEquals(0, result.getTotalElements());

                verify(orderRepository).findByCreatedBy(USER_A, pageable);
        }

        @Test
        void shouldChangeOrderStatusWhenUserIsOwner() {

                UUID orderId = UUID.randomUUID();
                Order order = createOrder(USER_A);

                when(orderRepository.findByIdAndCreatedBy(orderId, USER_A))
                                .thenReturn(Optional.of(order));

                when(orderRepository.save(any(Order.class)))
                                .thenAnswer(invocation -> invocation.getArgument(0));

                Order updatedOrder = orderService.changeStatus(
                                orderId,
                                USER_A,
                                OrderStatus.COLLECTED,
                                "Pedido coletado pela transportadora",
                                "Guarulhos/SP");

                assertEquals(OrderStatus.COLLECTED, updatedOrder.getStatus());
                assertEquals(2, updatedOrder.getStatusHistory().size());

                verify(orderRepository).save(order);
        }

        @Test
        void shouldNotChangeOrderStatusWhenUserIsNotOwner() {

                UUID orderId = UUID.randomUUID();

                when(orderRepository.findByIdAndCreatedBy(orderId, USER_B))
                                .thenReturn(Optional.empty());

                assertThrows(
                                ResourceNotFoundException.class,
                                () -> orderService.changeStatus(
                                                orderId,
                                                USER_B,
                                                OrderStatus.COLLECTED,
                                                "Tentativa de alteração",
                                                "Guarulhos/SP"));

                verify(orderRepository, never()).save(any(Order.class));
        }

        @Test
        void shouldRejectInvalidStatusTransition() {

                UUID orderId = UUID.randomUUID();
                Order order = createOrder(USER_A);

                when(orderRepository.findByIdAndCreatedBy(orderId, USER_A))
                                .thenReturn(Optional.of(order));

                assertThrows(
                                InvalidOrderStatusTransitionException.class,
                                () -> orderService.changeStatus(
                                                orderId,
                                                USER_A,
                                                OrderStatus.DELIVERED,
                                                "Tentativa de entrega",
                                                "São Paulo/SP"));

                verify(orderRepository, never()).save(any(Order.class));
        }

        @Test
        void shouldFindStatusHistoryWhenUserIsOwner() {

                UUID orderId = UUID.randomUUID();
                Pageable pageable = PageRequest.of(0, 10);

                when(orderRepository.findByIdAndCreatedBy(orderId, USER_A))
                                .thenReturn(Optional.of(createOrder(USER_A)));

                when(orderStatusHistoryRepository
                                .findByOrder_IdOrderByOccurredAtDesc(orderId, pageable))
                                .thenReturn(Page.empty(pageable));

                Page<?> result = orderService.findStatusHistory(
                                orderId, USER_A, pageable);

                assertEquals(0, result.getTotalElements());

                verify(orderStatusHistoryRepository)
                                .findByOrder_IdOrderByOccurredAtDesc(orderId, pageable);
        }

        @Test
        void shouldNotFindStatusHistoryWhenUserIsNotOwner() {

                UUID orderId = UUID.randomUUID();
                Pageable pageable = PageRequest.of(0, 10);

                when(orderRepository.findByIdAndCreatedBy(orderId, USER_B))
                                .thenReturn(Optional.empty());

                assertThrows(
                                ResourceNotFoundException.class,
                                () -> orderService.findStatusHistory(
                                                orderId, USER_B, pageable));

                verify(orderStatusHistoryRepository, never())
                                .findByOrder_IdOrderByOccurredAtDesc(
                                                any(), any());
        }

        private Order createOrder(Long createdBy) {

                return new Order(
                                "TF-ABC123DEF456",
                                createCustomer(),
                                createAddress("Guarulhos"),
                                createAddress("São Paulo"),
                                createdBy,
                                "Pedido de teste");
        }

        private Customer createCustomer() {

                return new Customer(
                                "Cliente Teste",
                                "12345678900",
                                "cliente@email.com",
                                "11999999999");
        }

        private Address createAddress(String city) {

                return new Address(
                                "Rua de Teste",
                                "100",
                                null,
                                "Centro",
                                city,
                                "SP",
                                "07000000",
                                "BR");
        }
}
