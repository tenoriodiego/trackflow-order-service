package br.com.trackflow.order.service.shared.validation;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;

import br.com.trackflow.order.service.customer.dto.request.CreateCustomerRequest;
import br.com.trackflow.order.service.order.dto.request.CreateOrderRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

class ApiValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void shouldRejectCustomerWithInvalidFields() {

        CreateCustomerRequest request = new CreateCustomerRequest(
                "",
                "12345678900",
                "email-invalido",
                "11999999999");

        var violations = validator.validate(request);

        assertFalse(violations.isEmpty());

        assertTrue(violations.stream().anyMatch(
                violation -> violation.getPropertyPath().toString().equals("name")));

        assertTrue(violations.stream().anyMatch(
                violation -> violation.getPropertyPath().toString().equals("email")));
    }

    @Test
    void shouldRejectOrderWithoutRequiredFields() {

        CreateOrderRequest request = new CreateOrderRequest(
                null,
                null,
                null,
                "");

        var violations = validator.validate(request);

        assertFalse(violations.isEmpty());
        assertTrue(violations.size() >= 4);
    }
}