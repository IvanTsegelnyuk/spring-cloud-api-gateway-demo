package com.example.catalog;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/products")
public class CatalogController {

    private final RestClient inventoryRestClient;
    private final Map<String, Product> products = Map.of(
            "p-100", new Product("p-100", "Mechanical Keyboard", 15998),
            "p-200", new Product("p-200", "USB-C Docking Station", 21999),
            "p-300", new Product("p-300", "Noise Cancelling Headphones", 32990)
    );

    public CatalogController(RestClient inventoryRestClient) {
        this.inventoryRestClient = inventoryRestClient;
    }

    @GetMapping
    public List<ProductResponse> products() {
        return products.values().stream()
                .map(ProductResponse::from)
                .toList();
    }

    @GetMapping("/{productId}")
    public ProductResponse product(@PathVariable String productId) {
        return ProductResponse.from(findProduct(productId));
    }

    @GetMapping("/{productId}/availability")
    public ProductAvailabilityResponse availability(
            @PathVariable String productId,
            @RequestParam(defaultValue = "1") int quantity
    ) {
        if (quantity <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "quantity must be positive");
        }

        Product product = findProduct(productId);
        InventoryResponse inventory = fetchInventory(productId);
        boolean available = inventory.availableQuantity() >= quantity;

        return new ProductAvailabilityResponse(
                product.id(),
                product.name(),
                product.priceCents(),
                quantity,
                inventory.availableQuantity(),
                available,
                inventory.warehouse(),
                List.of("catalog-service", inventory.sourceService())
        );
    }

    private Product findProduct(String productId) {
        Product product = products.get(productId);
        if (product == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found: " + productId);
        }
        return product;
    }

    private InventoryResponse fetchInventory(String productId) {
        try {
            return inventoryRestClient.get()
                    .uri("/inventory/{productId}", productId)
                    .retrieve()
                    .body(InventoryResponse.class);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().is4xxClientError()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Inventory not found: " + productId, ex);
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Inventory service returned an error", ex);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Inventory service is unavailable", ex);
        }
    }
}

record Product(String id, String name, int priceCents) {
}

record ProductResponse(String id, String name, int priceCents, String sourceService) {

    static ProductResponse from(Product product) {
        return new ProductResponse(product.id(), product.name(), product.priceCents(), "catalog-service");
    }
}

record ProductAvailabilityResponse(
        String productId,
        String productName,
        int unitPriceCents,
        int requestedQuantity,
        int availableQuantity,
        boolean available,
        String warehouse,
        List<String> callChain
) {
}

record InventoryResponse(String productId, int availableQuantity, String warehouse, String sourceService) {
}

