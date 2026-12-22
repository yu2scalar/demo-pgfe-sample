package com.example.demo_pgfe_sample.controller;

import com.example.demo_pgfe_sample.dto.ApiResponse;
import com.example.demo_pgfe_sample.dto.OrderDetailDto;
import com.example.demo_pgfe_sample.dto.PlaceOrderRequestDto;
import com.example.demo_pgfe_sample.dto.PlaceOrderResponseDto;
import com.example.demo_pgfe_sample.dto.ResponseStatusDto;
import com.example.demo_pgfe_sample.service.OrderService;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

// Business logic across the databases (OrderService: the PostgreSQL Frontend)
@RestController
public class OrderController {
    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping("/orders")
    public ResponseEntity<ApiResponse<PlaceOrderResponseDto>> placeOrder(@RequestBody PlaceOrderRequestDto request) {
        return ResponseEntity.ok(ApiResponse.success(orderService.placeOrder(request)));
    }

    @GetMapping("/orders/{order_id}")
    public ResponseEntity<ApiResponse<OrderDetailDto>> getOrder(@PathVariable("order_id") String order_id) {
        return ResponseEntity.ok(ApiResponse.success(orderService.getOrder(order_id)));
    }

    @PostMapping("/orders/{order_id}/cancel")
    public ResponseEntity<ApiResponse<Void>> cancelOrder(@PathVariable("order_id") String order_id) {
        ResponseStatusDto status = orderService.cancelOrder(order_id);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    // method = index (default) or scan: kept for the same API as the ScalarDB samples; the same query here
    @GetMapping("/customers/{customer_id}/orders")
    public ResponseEntity<ApiResponse<List<OrderDetailDto>>> getOrders(
            @PathVariable("customer_id") int customer_id,
            @RequestParam(value = "method", defaultValue = "index") String method) {
        return ResponseEntity.ok(ApiResponse.success(orderService.getOrdersByCustomerId(customer_id, method)));
    }
}
