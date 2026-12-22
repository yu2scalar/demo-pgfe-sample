package com.example.demo_pgfe_sample.controller;

import com.example.demo_pgfe_sample.service.OrderingStatementsService;
import com.example.demo_pgfe_sample.dto.OrderingStatementsDto;
import com.example.demo_pgfe_sample.dto.ApiResponse;
import com.example.demo_pgfe_sample.dto.ResponseStatusDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.lang.reflect.InvocationTargetException;
import java.util.List;

@RequestMapping(value = "/ordering-statements")
@RestController
public class OrderingStatementsController {
    private final OrderingStatementsService statementsService;

    public OrderingStatementsController(OrderingStatementsService statementsService) {
        this.statementsService = statementsService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Void>> insertOrderingStatements(@RequestBody OrderingStatementsDto statementsDto) {
        ResponseStatusDto status = statementsService.insertOrderingStatements(statementsDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @PostMapping("/upsert")
    public ResponseEntity<ApiResponse<Void>> upsertOrderingStatements(@RequestBody OrderingStatementsDto statementsDto) {
        ResponseStatusDto status = statementsService.upsertOrderingStatements(statementsDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @GetMapping("/{order_id}/{line_no}")
    public ResponseEntity<ApiResponse<OrderingStatementsDto>> getOrderingStatements(@PathVariable("order_id") String order_id, @PathVariable("line_no") Integer line_no) {
        OrderingStatementsDto statementsDto = OrderingStatementsDto.builder()
            .orderId(order_id)
                .lineNo(line_no)
            .build();
        OrderingStatementsDto result = statementsService.getOrderingStatements(statementsDto);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<Void>> updateOrderingStatements(@RequestBody OrderingStatementsDto statementsDto) {
        ResponseStatusDto status = statementsService.updateOrderingStatements(statementsDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @DeleteMapping("/{order_id}/{line_no}")
    public ResponseEntity<ApiResponse<Void>> deleteOrderingStatements(@PathVariable("order_id") String order_id, @PathVariable("line_no") Integer line_no) {
        OrderingStatementsDto statementsDto = OrderingStatementsDto.builder()
            .orderId(order_id)
                .lineNo(line_no)
            .build();
        ResponseStatusDto status = statementsService.deleteOrderingStatements(statementsDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @GetMapping("/scan-by-pk/{order_id}")
    public ResponseEntity<ApiResponse<List<OrderingStatementsDto>>> getOrderingStatementsByPk(@PathVariable("order_id") String order_id) {
        OrderingStatementsDto statementsDto = OrderingStatementsDto.builder()
            .orderId(order_id)
            .build();
        List<OrderingStatementsDto> result = statementsService.getOrderingStatementsListByPk(statementsDto);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/scan-all")
    public ResponseEntity<ApiResponse<List<OrderingStatementsDto>>> getOrderingStatementsListAll() {
        List<OrderingStatementsDto> result = statementsService.getOrderingStatementsListAll();
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
