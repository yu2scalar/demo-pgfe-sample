package com.example.demo_pgfe_sample.controller;

import com.example.demo_pgfe_sample.service.InventoryItemsService;
import com.example.demo_pgfe_sample.dto.InventoryItemsDto;
import com.example.demo_pgfe_sample.dto.ApiResponse;
import com.example.demo_pgfe_sample.dto.ResponseStatusDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.lang.reflect.InvocationTargetException;
import java.util.List;

@RequestMapping(value = "/inventory-items")
@RestController
public class InventoryItemsController {
    private final InventoryItemsService itemsService;

    public InventoryItemsController(InventoryItemsService itemsService) {
        this.itemsService = itemsService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Void>> insertInventoryItems(@RequestBody InventoryItemsDto itemsDto) {
        ResponseStatusDto status = itemsService.insertInventoryItems(itemsDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @PostMapping("/upsert")
    public ResponseEntity<ApiResponse<Void>> upsertInventoryItems(@RequestBody InventoryItemsDto itemsDto) {
        ResponseStatusDto status = itemsService.upsertInventoryItems(itemsDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @GetMapping("/{item_id}")
    public ResponseEntity<ApiResponse<InventoryItemsDto>> getInventoryItems(@PathVariable("item_id") Integer item_id) {
        InventoryItemsDto itemsDto = InventoryItemsDto.builder()
            .itemId(item_id)
            .build();
        InventoryItemsDto result = itemsService.getInventoryItems(itemsDto);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @PutMapping
    public ResponseEntity<ApiResponse<Void>> updateInventoryItems(@RequestBody InventoryItemsDto itemsDto) {
        ResponseStatusDto status = itemsService.updateInventoryItems(itemsDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    @DeleteMapping("/{item_id}")
    public ResponseEntity<ApiResponse<Void>> deleteInventoryItems(@PathVariable("item_id") Integer item_id) {
        InventoryItemsDto itemsDto = InventoryItemsDto.builder()
            .itemId(item_id)
            .build();
        ResponseStatusDto status = itemsService.deleteInventoryItems(itemsDto);
        return ResponseEntity.ok(ApiResponse.fromResponseStatus(status));
    }

    // A delivery: add qty to the stock
    @PostMapping("/{item_id}/add-stock")
    public ResponseEntity<ApiResponse<InventoryItemsDto>> addStock(@PathVariable("item_id") Integer item_id,
            @RequestParam("qty") int qty) {
        return ResponseEntity.ok(ApiResponse.success(itemsService.addStock(item_id, qty)));
    }

    @GetMapping("/scan-by-pk/{item_id}")
    public ResponseEntity<ApiResponse<List<InventoryItemsDto>>> getInventoryItemsByPk(@PathVariable("item_id") Integer item_id) {
        InventoryItemsDto itemsDto = InventoryItemsDto.builder()
            .itemId(item_id)
            .build();
        List<InventoryItemsDto> result = itemsService.getInventoryItemsListByPk(itemsDto);
        return ResponseEntity.ok(ApiResponse.success(result));
    }

    @GetMapping("/scan-all")
    public ResponseEntity<ApiResponse<List<InventoryItemsDto>>> getInventoryItemsListAll() {
        List<InventoryItemsDto> result = itemsService.getInventoryItemsListAll();
        return ResponseEntity.ok(ApiResponse.success(result));
    }
}
