package com.example.demo_pgfe_sample.service;

import com.example.demo_pgfe_sample.dto.InventoryItemsDto;
import com.example.demo_pgfe_sample.dto.ResponseStatusDto;
import com.example.demo_pgfe_sample.exception.CustomException;
import com.example.demo_pgfe_sample.mapper.InventoryItemsMapper;
import com.example.demo_pgfe_sample.model.InventoryItems;
import com.example.demo_pgfe_sample.repository.InventoryItemsRepository;
import java.util.List;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * CRUD of one table. Each method is one transaction (@Transactional), run again on a conflict
 * (@Retryable, retry.* in application.properties).
 *
 * Each transaction is a ScalarDB transaction (Consensus Commit) through the PostgreSQL Frontend,
 * even though it touches one table only.
 */
@Service
@Transactional
@Retryable(includes = TransientDataAccessException.class, maxRetriesString = "${retry.max-retries}",
        delayString = "${retry.delay-ms}", multiplierString = "${retry.multiplier}",
        maxDelayString = "${retry.max-delay-ms}")
public class InventoryItemsService {
    private final InventoryItemsRepository itemsRepository;

    public InventoryItemsService(InventoryItemsRepository itemsRepository) {
        this.itemsRepository = itemsRepository;
    }

    // Create Record
    public ResponseStatusDto insertInventoryItems(InventoryItemsDto itemsDto) throws CustomException {
        InventoryItems items = InventoryItemsMapper.mapToInventoryItems(itemsDto);
        itemsRepository.insertInventoryItems(items);
        return ok();
    }

    // Upsert Record
    public ResponseStatusDto upsertInventoryItems(InventoryItemsDto itemsDto) throws CustomException {
        InventoryItems items = InventoryItemsMapper.mapToInventoryItems(itemsDto);
        itemsRepository.upsertInventoryItems(items);
        return ok();
    }

    // Retrieve Record
    public InventoryItemsDto getInventoryItems(InventoryItemsDto itemsDto) throws CustomException {
        InventoryItems items = InventoryItemsMapper.mapToInventoryItems(itemsDto);
        return InventoryItemsMapper.mapToInventoryItemsDto(itemsRepository.getInventoryItems(items));
    }

    // Update Record
    public ResponseStatusDto updateInventoryItems(InventoryItemsDto itemsDto) throws CustomException {
        InventoryItems items = InventoryItemsMapper.mapToInventoryItems(itemsDto);
        itemsRepository.updateInventoryItems(items);
        return ok();
    }

    // Delete Record
    public ResponseStatusDto deleteInventoryItems(InventoryItemsDto itemsDto) throws CustomException {
        InventoryItems items = InventoryItemsMapper.mapToInventoryItems(itemsDto);
        itemsRepository.deleteInventoryItems(items);
        return ok();
    }

    // Retrieve All Records
    public List<InventoryItemsDto> getInventoryItemsListAll() throws CustomException {
        return InventoryItemsMapper.mapToInventoryItemsDtoList(itemsRepository.getInventoryItemsListAll());
    }

    // Retrieve Records by Partition Key
    public List<InventoryItemsDto> getInventoryItemsListByPk(InventoryItemsDto itemsDto) throws CustomException {
        InventoryItems items = InventoryItemsMapper.mapToInventoryItems(itemsDto);
        return InventoryItemsMapper.mapToInventoryItemsDtoList(itemsRepository.getInventoryItemsListByPk(items));
    }

    // AddStock: a delivery arrives - add qty to the item's stock. Orders (OrderService) may reduce the
    // same row at the same time: if two transactions read the same stock and both write it back, ScalarDB
    // finds the conflict and one of them fails (40001) and is run again (@Retryable), so neither update
    // is lost.
    public InventoryItemsDto addStock(int itemId, int qty) throws CustomException {
        if (qty <= 0) {
            throw new CustomException("qty must be positive: " + qty, OrderRules.INVALID_REQUEST);
        }
        InventoryItems item = itemsRepository.getInventoryItems(InventoryItems.builder().itemId(itemId).build());
        item.setStock(item.getStock() + qty);
        itemsRepository.updateInventoryItems(item);
        return InventoryItemsMapper.mapToInventoryItemsDto(item);
    }

    private static ResponseStatusDto ok() {
        return ResponseStatusDto.builder().code(0).message("").build();
    }
}
