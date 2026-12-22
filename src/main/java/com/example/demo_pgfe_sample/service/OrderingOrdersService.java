package com.example.demo_pgfe_sample.service;

import com.example.demo_pgfe_sample.dto.OrderingOrdersDto;
import com.example.demo_pgfe_sample.dto.ResponseStatusDto;
import com.example.demo_pgfe_sample.exception.CustomException;
import com.example.demo_pgfe_sample.mapper.OrderingOrdersMapper;
import com.example.demo_pgfe_sample.model.OrderingOrders;
import com.example.demo_pgfe_sample.repository.OrderingOrdersRepository;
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
public class OrderingOrdersService {
    private final OrderingOrdersRepository ordersRepository;

    public OrderingOrdersService(OrderingOrdersRepository ordersRepository) {
        this.ordersRepository = ordersRepository;
    }

    // Create Record
    public ResponseStatusDto insertOrderingOrders(OrderingOrdersDto ordersDto) throws CustomException {
        OrderingOrders orders = OrderingOrdersMapper.mapToOrderingOrders(ordersDto);
        ordersRepository.insertOrderingOrders(orders);
        return ok();
    }

    // Upsert Record
    public ResponseStatusDto upsertOrderingOrders(OrderingOrdersDto ordersDto) throws CustomException {
        OrderingOrders orders = OrderingOrdersMapper.mapToOrderingOrders(ordersDto);
        ordersRepository.upsertOrderingOrders(orders);
        return ok();
    }

    // Retrieve Record
    public OrderingOrdersDto getOrderingOrders(OrderingOrdersDto ordersDto) throws CustomException {
        OrderingOrders orders = OrderingOrdersMapper.mapToOrderingOrders(ordersDto);
        return OrderingOrdersMapper.mapToOrderingOrdersDto(ordersRepository.getOrderingOrders(orders));
    }

    // Update Record
    public ResponseStatusDto updateOrderingOrders(OrderingOrdersDto ordersDto) throws CustomException {
        OrderingOrders orders = OrderingOrdersMapper.mapToOrderingOrders(ordersDto);
        ordersRepository.updateOrderingOrders(orders);
        return ok();
    }

    // Delete Record
    public ResponseStatusDto deleteOrderingOrders(OrderingOrdersDto ordersDto) throws CustomException {
        OrderingOrders orders = OrderingOrdersMapper.mapToOrderingOrders(ordersDto);
        ordersRepository.deleteOrderingOrders(orders);
        return ok();
    }

    // Retrieve All Records
    public List<OrderingOrdersDto> getOrderingOrdersListAll() throws CustomException {
        return OrderingOrdersMapper.mapToOrderingOrdersDtoList(ordersRepository.getOrderingOrdersListAll());
    }

    // Retrieve Records by Partition Key
    public List<OrderingOrdersDto> getOrderingOrdersListByPk(OrderingOrdersDto ordersDto) throws CustomException {
        OrderingOrders orders = OrderingOrdersMapper.mapToOrderingOrders(ordersDto);
        return OrderingOrdersMapper.mapToOrderingOrdersDtoList(ordersRepository.getOrderingOrdersListByPk(orders));
    }

    private static ResponseStatusDto ok() {
        return ResponseStatusDto.builder().code(0).message("").build();
    }
}
