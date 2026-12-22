package com.example.demo_pgfe_sample.controller;

import com.example.demo_pgfe_sample.service.CustomerCustomersService;
import com.example.demo_pgfe_sample.dto.CustomerCustomersDto;
import com.example.demo_pgfe_sample.dto.ApiResponse;
import com.example.demo_pgfe_sample.dto.ResponseStatusDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.lang.reflect.InvocationTargetException;
import java.util.List;

@RequestMapping(value = "/customer-customers")
@RestController
public class CustomerCustomersController {
    private final CustomerCustomersService customersService;

    public CustomerCustomersController(CustomerCustomersService customersService) {
        this.customersService = customersService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Void>> insertCustomerCustomers(@RequestBody CustomerCustomersDto customersDto) {
        ResponseStatusDto status = customersService.insertCustomerCustomers(customersDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @PostMapping("/upsert")
    public ResponseEntity<ApiResponse<Void>> upsertCustomerCustomers(@RequestBody CustomerCustomersDto customersDto) {
        ResponseStatusDto status = customersService.upsertCustomerCustomers(customersDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @GetMapping("/{customer_id}")
    public ResponseEntity<ApiResponse<CustomerCustomersDto>> getCustomerCustomers(@PathVariable("customer_id") Integer customer_id) {
        CustomerCustomersDto customersDto = CustomerCustomersDto.builder()
            .customerId(customer_id)
            .build();
        CustomerCustomersDto result = customersService.getCustomerCustomers(customersDto);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<Void>> updateCustomerCustomers(@RequestBody CustomerCustomersDto customersDto) {
        ResponseStatusDto status = customersService.updateCustomerCustomers(customersDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @DeleteMapping("/{customer_id}")
    public ResponseEntity<ApiResponse<Void>> deleteCustomerCustomers(@PathVariable("customer_id") Integer customer_id) {
        CustomerCustomersDto customersDto = CustomerCustomersDto.builder()
            .customerId(customer_id)
            .build();
        ResponseStatusDto status = customersService.deleteCustomerCustomers(customersDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @GetMapping("/scan-by-pk/{customer_id}")
    public ResponseEntity<ApiResponse<List<CustomerCustomersDto>>> getCustomerCustomersByPk(@PathVariable("customer_id") Integer customer_id) {
        CustomerCustomersDto customersDto = CustomerCustomersDto.builder()
            .customerId(customer_id)
            .build();
        List<CustomerCustomersDto> result = customersService.getCustomerCustomersListByPk(customersDto);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/scan-all")
    public ResponseEntity<ApiResponse<List<CustomerCustomersDto>>> getCustomerCustomersListAll() {
        List<CustomerCustomersDto> result = customersService.getCustomerCustomersListAll();
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
