package com.example.demo_pgfe_sample.service;

import com.example.demo_pgfe_sample.dto.CustomerCustomersDto;
import com.example.demo_pgfe_sample.dto.ResponseStatusDto;
import com.example.demo_pgfe_sample.exception.CustomException;
import com.example.demo_pgfe_sample.mapper.CustomerCustomersMapper;
import com.example.demo_pgfe_sample.model.CustomerCustomers;
import com.example.demo_pgfe_sample.repository.CustomerCustomersRepository;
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
public class CustomerCustomersService {
    private final CustomerCustomersRepository customersRepository;

    public CustomerCustomersService(CustomerCustomersRepository customersRepository) {
        this.customersRepository = customersRepository;
    }

    // Create Record
    public ResponseStatusDto insertCustomerCustomers(CustomerCustomersDto customersDto) throws CustomException {
        CustomerCustomers customers = CustomerCustomersMapper.mapToCustomerCustomers(customersDto);
        customersRepository.insertCustomerCustomers(customers);
        return ok();
    }

    // Upsert Record
    public ResponseStatusDto upsertCustomerCustomers(CustomerCustomersDto customersDto) throws CustomException {
        CustomerCustomers customers = CustomerCustomersMapper.mapToCustomerCustomers(customersDto);
        customersRepository.upsertCustomerCustomers(customers);
        return ok();
    }

    // Retrieve Record
    public CustomerCustomersDto getCustomerCustomers(CustomerCustomersDto customersDto) throws CustomException {
        CustomerCustomers customers = CustomerCustomersMapper.mapToCustomerCustomers(customersDto);
        return CustomerCustomersMapper.mapToCustomerCustomersDto(customersRepository.getCustomerCustomers(customers));
    }

    // Update Record
    public ResponseStatusDto updateCustomerCustomers(CustomerCustomersDto customersDto) throws CustomException {
        CustomerCustomers customers = CustomerCustomersMapper.mapToCustomerCustomers(customersDto);
        customersRepository.updateCustomerCustomers(customers);
        return ok();
    }

    // Delete Record
    public ResponseStatusDto deleteCustomerCustomers(CustomerCustomersDto customersDto) throws CustomException {
        CustomerCustomers customers = CustomerCustomersMapper.mapToCustomerCustomers(customersDto);
        customersRepository.deleteCustomerCustomers(customers);
        return ok();
    }

    // Retrieve All Records
    public List<CustomerCustomersDto> getCustomerCustomersListAll() throws CustomException {
        return CustomerCustomersMapper.mapToCustomerCustomersDtoList(customersRepository.getCustomerCustomersListAll());
    }

    // Retrieve Records by Partition Key
    public List<CustomerCustomersDto> getCustomerCustomersListByPk(CustomerCustomersDto customersDto) throws CustomException {
        CustomerCustomers customers = CustomerCustomersMapper.mapToCustomerCustomers(customersDto);
        return CustomerCustomersMapper.mapToCustomerCustomersDtoList(customersRepository.getCustomerCustomersListByPk(customers));
    }

    private static ResponseStatusDto ok() {
        return ResponseStatusDto.builder().code(0).message("").build();
    }
}
