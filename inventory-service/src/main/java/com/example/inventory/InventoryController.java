package com.example.inventory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/inventory")
public class InventoryController {

    private final Map<String, StockItem> stock = new ConcurrentHashMap<>(Map.of(
            "p-100", new StockItem("p-100", 12, "Vladivostok warehouse"),
            "p-200", new StockItem("p-200", 1, "Moscow warehouse"),
            "p-300", new StockItem("p-300", 0, "Novosibirsk warehouse")
    ));

    @GetMapping("/{productId}")
    public StockResponse stock(@PathVariable String productId) {
        StockItem item = findStock(productId);
        return StockResponse.from(item);
    }

    @PutMapping("/{productId}")
    public StockResponse updateStock(@PathVariable String productId, @RequestBody UpdateStockRequest request) {
        if (request.availableQuantity() < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "availableQuantity must be >= 0");
        }

        StockItem updated = new StockItem(productId, request.availableQuantity(), request.warehouse());
        stock.put(productId, updated);

        return StockResponse.from(updated);
    }

    private StockItem findStock(String productId) {
        StockItem item = stock.get(productId);
        if (item == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Stock item not found: " + productId);
        }
        return item;
    }
}

record UpdateStockRequest(int availableQuantity, String warehouse) {
}

record StockItem(String productId, int availableQuantity, String warehouse) {
}

record StockResponse(String productId, int availableQuantity, String warehouse, String sourceService) {

    static StockResponse from(StockItem item) {
        return new StockResponse(
                item.productId(),
                item.availableQuantity(),
                item.warehouse(),
                "inventory-service"
        );
    }
}

