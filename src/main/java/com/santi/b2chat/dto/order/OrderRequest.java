package com.santi.b2chat.dto.order;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OrderRequest {

    // El userId no viaja en el body: se obtiene del JWT autenticado (ver
    // OrderController.create() / security.CurrentUserContext).
    @NotEmpty
    @Valid
    private List<OrderItemRequest> items;
}
