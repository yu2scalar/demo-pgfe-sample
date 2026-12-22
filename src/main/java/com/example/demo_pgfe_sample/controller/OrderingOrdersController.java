package com.example.demo_pgfe_sample.controller;

import com.example.demo_pgfe_sample.service.OrderingOrdersService;
import com.example.demo_pgfe_sample.dto.OrderingOrdersDto;
import com.example.demo_pgfe_sample.dto.ApiResponse;
import com.example.demo_pgfe_sample.dto.ResponseStatusDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.lang.reflect.InvocationTargetException;
import java.util.List;

@RequestMapping(value = "/ordering-orders")
@RestController
public class OrderingOrdersController {
    private final OrderingOrdersService ordersService;

    public OrderingOrdersController(OrderingOrdersService ordersService) {
        this.ordersService = ordersService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Void>> insertOrderingOrders(@RequestBody OrderingOrdersDto ordersDto) {
        ResponseStatusDto status = ordersService.insertOrderingOrders(ordersDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @PostMapping("/upsert")
    public ResponseEntity<ApiResponse<Void>> upsertOrderingOrders(@RequestBody OrderingOrdersDto ordersDto) {
        ResponseStatusDto status = ordersService.upsertOrderingOrders(ordersDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @GetMapping("/{order_id}")
    public ResponseEntity<ApiResponse<OrderingOrdersDto>> getOrderingOrders(@PathVariable("order_id") String order_id) {
        OrderingOrdersDto ordersDto = OrderingOrdersDto.builder()
            .orderId(order_id)
            .build();
        OrderingOrdersDto result = ordersService.getOrderingOrders(ordersDto);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<Void>> updateOrderingOrders(@RequestBody OrderingOrdersDto ordersDto) {
        ResponseStatusDto status = ordersService.updateOrderingOrders(ordersDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @DeleteMapping("/{order_id}")
    public ResponseEntity<ApiResponse<Void>> deleteOrderingOrders(@PathVariable("order_id") String order_id) {
        OrderingOrdersDto ordersDto = OrderingOrdersDto.builder()
            .orderId(order_id)
            .build();
        ResponseStatusDto status = ordersService.deleteOrderingOrders(ordersDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @GetMapping("/scan-by-pk/{order_id}")
    public ResponseEntity<ApiResponse<List<OrderingOrdersDto>>> getOrderingOrdersByPk(@PathVariable("order_id") String order_id) {
        OrderingOrdersDto ordersDto = OrderingOrdersDto.builder()
            .orderId(order_id)
            .build();
        List<OrderingOrdersDto> result = ordersService.getOrderingOrdersListByPk(ordersDto);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/scan-all")
    public ResponseEntity<ApiResponse<List<OrderingOrdersDto>>> getOrderingOrdersListAll() {
        List<OrderingOrdersDto> result = ordersService.getOrderingOrdersListAll();
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
