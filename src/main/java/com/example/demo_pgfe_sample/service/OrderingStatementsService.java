package com.example.demo_pgfe_sample.service;

import com.example.demo_pgfe_sample.dto.OrderingStatementsDto;
import com.example.demo_pgfe_sample.dto.ResponseStatusDto;
import com.example.demo_pgfe_sample.exception.CustomException;
import com.example.demo_pgfe_sample.mapper.OrderingStatementsMapper;
import com.example.demo_pgfe_sample.model.OrderingStatements;
import com.example.demo_pgfe_sample.repository.OrderingStatementsRepository;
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
public class OrderingStatementsService {
    private final OrderingStatementsRepository statementsRepository;

    public OrderingStatementsService(OrderingStatementsRepository statementsRepository) {
        this.statementsRepository = statementsRepository;
    }

    // Create Record
    public ResponseStatusDto insertOrderingStatements(OrderingStatementsDto statementsDto) throws CustomException {
        OrderingStatements statements = OrderingStatementsMapper.mapToOrderingStatements(statementsDto);
        statementsRepository.insertOrderingStatements(statements);
        return ok();
    }

    // Upsert Record
    public ResponseStatusDto upsertOrderingStatements(OrderingStatementsDto statementsDto) throws CustomException {
        OrderingStatements statements = OrderingStatementsMapper.mapToOrderingStatements(statementsDto);
        statementsRepository.upsertOrderingStatements(statements);
        return ok();
    }

    // Retrieve Record
    public OrderingStatementsDto getOrderingStatements(OrderingStatementsDto statementsDto) throws CustomException {
        OrderingStatements statements = OrderingStatementsMapper.mapToOrderingStatements(statementsDto);
        return OrderingStatementsMapper.mapToOrderingStatementsDto(statementsRepository.getOrderingStatements(statements));
    }

    // Update Record
    public ResponseStatusDto updateOrderingStatements(OrderingStatementsDto statementsDto) throws CustomException {
        OrderingStatements statements = OrderingStatementsMapper.mapToOrderingStatements(statementsDto);
        statementsRepository.updateOrderingStatements(statements);
        return ok();
    }

    // Delete Record
    public ResponseStatusDto deleteOrderingStatements(OrderingStatementsDto statementsDto) throws CustomException {
        OrderingStatements statements = OrderingStatementsMapper.mapToOrderingStatements(statementsDto);
        statementsRepository.deleteOrderingStatements(statements);
        return ok();
    }

    // Retrieve All Records
    public List<OrderingStatementsDto> getOrderingStatementsListAll() throws CustomException {
        return OrderingStatementsMapper.mapToOrderingStatementsDtoList(statementsRepository.getOrderingStatementsListAll());
    }

    // Retrieve Records by Partition Key
    public List<OrderingStatementsDto> getOrderingStatementsListByPk(OrderingStatementsDto statementsDto) throws CustomException {
        OrderingStatements statements = OrderingStatementsMapper.mapToOrderingStatements(statementsDto);
        return OrderingStatementsMapper.mapToOrderingStatementsDtoList(statementsRepository.getOrderingStatementsListByPk(statements));
    }

    private static ResponseStatusDto ok() {
        return ResponseStatusDto.builder().code(0).message("").build();
    }
}
