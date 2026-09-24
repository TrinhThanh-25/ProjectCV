package com.example.demo.catalog.converter;

import com.example.demo.catalog.dto.request.InventoryRequest;
import com.example.demo.catalog.dto.response.InventoryResponse;
import com.example.demo.catalog.entity.Inventory;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class InventoryConverter {

    public Inventory toEntity(InventoryRequest inventoryRequest) {
        Inventory inventory = new Inventory();
        inventory.setOnHandQuantity(inventoryRequest.getOnHandQuantity());
        inventory.setReservedQuantity(inventoryRequest.getReservedQuantity());
        return inventory;
    }

    public InventoryResponse toResponse(Inventory inventory) {
        InventoryResponse inventoryResponse = new InventoryResponse();
        inventoryResponse.setId(inventory.getId());
        inventoryResponse.setOnHandQuantity(inventory.getOnHandQuantity());
        inventoryResponse.setReservedQuantity(inventory.getReservedQuantity());
        inventoryResponse.setProductVariantId(
            inventory.getProductVariant() == null ? null : inventory.getProductVariant().getId()
        );
        return inventoryResponse;
    }

    public List<InventoryResponse> toResponseList(List<Inventory> entities) {
        return entities.stream().map(this::toResponse).toList();
    }

    public void updateEntity(
            InventoryRequest inventoryRequest,
            Inventory inventory
    ) {
        inventory.setOnHandQuantity(inventoryRequest.getOnHandQuantity());
        inventory.setReservedQuantity(inventoryRequest.getReservedQuantity());
    }
}
