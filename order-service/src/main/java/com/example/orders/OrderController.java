package com.example.orders;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final RestClient catalogRestClient;
    private final AtomicLong sequence = new AtomicLong(1000);
    private final Map<String, OrderResponse> orders = new ConcurrentHashMap<>();

    public OrderController(RestClient catalogRestClient) {
        this.catalogRestClient = catalogRestClient;
    }

    @GetMapping
    public List<OrderResponse> orders() {
        return orders.values().stream()
                .sorted((left, right) -> left.id().compareTo(right.id()))
                .toList();
    }

    @GetMapping("/{orderId}")
    public OrderResponse order(@PathVariable String orderId) {
        OrderResponse order = orders.get(orderId);
        if (order == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found: " + orderId);
        }
        return order;
    }

    @GetMapping("/preview")
    public OrderPreviewResponse preview(
            @RequestParam String productId,
            @RequestParam(defaultValue = "1") int quantity
    ) {
        if (quantity <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "quantity must be positive");
        }

        ProductAvailability availability = fetchAvailability(productId, quantity);
        return toPreview(availability);
    }

    @PostMapping
    public OrderResponse createOrder(
            @RequestBody CreateOrderRequest request,
            @RequestHeader(value = "X-User-Name", defaultValue = "direct-call") String username
    ) {
        if (request.quantity() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "quantity must be positive");
        }

        ProductAvailability availability = fetchAvailability(request.productId(), request.quantity());
        if (!availability.available()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Not enough stock for product " + request.productId());
        }

        String orderId = "o-" + sequence.incrementAndGet();
        OrderResponse order = new OrderResponse(
                orderId,
                username,
                availability.productId(),
                availability.productName(),
                availability.requestedQuantity(),
                availability.unitPriceCents() * availability.requestedQuantity(),
                "CREATED",
                Instant.now().toString(),
                withOrderService(availability.callChain())
        );
        orders.put(orderId, order);

        return order;
    }

    @GetMapping("/admin")
    public AdminOrdersResponse admin(
            @RequestHeader(value = "X-User-Name", defaultValue = "direct-call") String username,
            @RequestHeader(value = "X-User-Roles", defaultValue = "") String roles
    ) {
        return new AdminOrdersResponse(
                orders.size(),
                username,
                roles,
                "This endpoint is protected by the API Gateway: only ADMIN can call it through port 8080."
        );
    }

    private OrderPreviewResponse toPreview(ProductAvailability availability) {
        return new OrderPreviewResponse(
                availability.productId(),
                availability.productName(),
                availability.unitPriceCents(),
                availability.requestedQuantity(),
                availability.availableQuantity(),
                availability.available(),
                availability.available()
                        ? "Order can be created"
                        : "Not enough stock",
                withOrderService(availability.callChain())
        );
    }

    private ProductAvailability fetchAvailability(String productId, int quantity) {
        try {
            return catalogRestClient.get()
                    .uri("/products/{productId}/availability?quantity={quantity}", productId, quantity)
                    .retrieve()
                    .body(ProductAvailability.class);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().is4xxClientError()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product cannot be checked: " + productId, ex);
            }
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Catalog service returned an error", ex);
        } catch (RestClientException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Catalog service is unavailable", ex);
        }
    }

    private List<String> withOrderService(List<String> downstreamChain) {
        List<String> chain = new ArrayList<>();
        chain.add("order-service");
        chain.addAll(downstreamChain);
        return chain;
    }
}

record CreateOrderRequest(String productId, int quantity) {
}

record OrderPreviewResponse(
        String productId,
        String productName,
        int unitPriceCents,
        int requestedQuantity,
        int availableQuantity,
        boolean canCreateOrder,
        String decision,
        List<String> callChain
) {
}

record OrderResponse(
        String id,
        String createdBy,
        String productId,
        String productName,
        int quantity,
        int totalPriceCents,
        String status,
        String createdAt,
        List<String> callChain
) {
}

record ProductAvailability(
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

record AdminOrdersResponse(int orderCount, String requestedBy, String roles, String note) {
}

