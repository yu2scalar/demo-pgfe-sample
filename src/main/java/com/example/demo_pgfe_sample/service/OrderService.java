package com.example.demo_pgfe_sample.service;

import com.example.demo_pgfe_sample.dto.OrderDetailDto;
import com.example.demo_pgfe_sample.dto.OrderDetailLineDto;
import com.example.demo_pgfe_sample.dto.OrderLineDto;
import com.example.demo_pgfe_sample.dto.PlaceOrderRequestDto;
import com.example.demo_pgfe_sample.dto.PlaceOrderResponseDto;
import com.example.demo_pgfe_sample.dto.ResponseStatusDto;
import com.example.demo_pgfe_sample.exception.CustomException;
import com.example.demo_pgfe_sample.model.CustomerCustomers;
import com.example.demo_pgfe_sample.model.InventoryItems;
import com.example.demo_pgfe_sample.model.OrderingOrders;
import com.example.demo_pgfe_sample.model.OrderingStatements;
import com.example.demo_pgfe_sample.repository.CustomerCustomersRepository;
import com.example.demo_pgfe_sample.repository.InventoryItemsRepository;
import com.example.demo_pgfe_sample.repository.OrderingOrdersRepository;
import com.example.demo_pgfe_sample.repository.OrderingStatementsRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business logic across the namespaces: PlaceOrder / GetOrder / GetOrders / CancelOrder.
 *
 * A placed order reduces stock in inventory, charges the customer in customer and writes the order
 * and its statements in ordering: three namespaces (in PostgreSQL's terms, three schemas). Through the
 * PostgreSQL Frontend of ScalarDB Cluster this is one transaction: one ScalarDB transaction
 * (Consensus Commit) over the namespaces, in PostgreSQL's SQL, wherever the Cluster stores them.
 *
 * Each method is one transaction (@Transactional, READ COMMITTED), run again on a conflict
 * (@Retryable). Rows are read with plain SELECT, checked and written back. The PostgreSQL Frontend
 * does not lock rows on a read (it does not take FOR UPDATE as a lock), and it does not need to:
 * when two transactions read the same row (an item's stock, a customer's credit, an order's
 * status) and both write it back, ScalarDB finds the conflict and one of them fails with 40001,
 * often at COMMIT. The commit fails inside @Transactional, so @Retryable, which wraps it, runs the
 * method again in a new transaction, which reads the row as the other transaction left it. No
 * update is lost.
 */
@Service
@Transactional
@Retryable(includes = TransientDataAccessException.class, maxRetriesString = "${retry.max-retries}",
        delayString = "${retry.delay-ms}", multiplierString = "${retry.multiplier}",
        maxDelayString = "${retry.max-delay-ms}")
public class OrderService {

    private final CustomerCustomersRepository customersRepository;
    private final InventoryItemsRepository itemsRepository;
    private final OrderingOrdersRepository ordersRepository;
    private final OrderingStatementsRepository statementsRepository;

    public OrderService(CustomerCustomersRepository customersRepository,
            InventoryItemsRepository itemsRepository,
            OrderingOrdersRepository ordersRepository,
            OrderingStatementsRepository statementsRepository) {
        this.customersRepository = customersRepository;
        this.itemsRepository = itemsRepository;
        this.ordersRepository = ordersRepository;
        this.statementsRepository = statementsRepository;
    }

    // PlaceOrder: reduce stock, charge the customer, write the order and its statements
    public PlaceOrderResponseDto placeOrder(PlaceOrderRequestDto request) throws CustomException {
        OrderRules.validate(request);
        String orderId = UUID.randomUUID().toString();
        List<OrderLineDto> lines = request.getItems();
        OrderingStatements[] statements = new OrderingStatements[lines.size()];
        long totalAmount = 0;
        for (int i = 0; i < lines.size(); i++) {
            OrderLineDto line = lines.get(i);
            InventoryItems item = itemsRepository.getInventoryItems(
                InventoryItems.builder().itemId(line.getItemId()).build());
            if (item.getStock() < line.getQty()) {
                throw new CustomException("Out of stock: item_id=" + line.getItemId()
                    + ", stock=" + item.getStock() + ", qty=" + line.getQty(), OrderRules.OUT_OF_STOCK);
            }
            item.setStock(item.getStock() - line.getQty());
            itemsRepository.updateInventoryItems(item);
            totalAmount += item.getPrice() * line.getQty();
            statements[i] = OrderingStatements.builder()
                .orderId(orderId)
                .lineNo(i + 1)
                .itemId(line.getItemId())
                .qty(line.getQty())
                .unitPrice(item.getPrice())
                .build();
        }

        CustomerCustomers customer = customersRepository.getCustomerCustomers(
            CustomerCustomers.builder().customerId(request.getCustomerId()).build());
        if (customer.getCreditTotal() + totalAmount > customer.getCreditLimit()) {
            throw new CustomException("Credit limit exceeded: customer_id=" + request.getCustomerId()
                + ", credit_total=" + customer.getCreditTotal() + ", amount=" + totalAmount
                + ", credit_limit=" + customer.getCreditLimit(), OrderRules.CREDIT_LIMIT_EXCEEDED);
        }
        customer.setCreditTotal(customer.getCreditTotal() + totalAmount);
        customersRepository.updateCustomerCustomers(customer);

        ordersRepository.insertOrderingOrders(OrderingOrders.builder()
            .orderId(orderId)
            .customerId(request.getCustomerId())
            .createdAt(System.currentTimeMillis())
            .status(OrderRules.STATUS_ORDERED)
            .totalAmount(totalAmount)
            .build());
        for (OrderingStatements statement : statements) {
            statementsRepository.insertOrderingStatements(statement);
        }
        return PlaceOrderResponseDto.builder().orderId(orderId).totalAmount(totalAmount).build();
    }

    // GetOrder: the order, its statements and the item names
    public OrderDetailDto getOrder(String orderId) throws CustomException {
        OrderingOrders order = ordersRepository.getOrderingOrders(
            OrderingOrders.builder().orderId(orderId).build());
        return buildOrderDetail(order);
    }

    // GetOrders: all orders of a customer, newest first.
    // method = "index" or "scan": accepted for the same API as the ScalarDB samples;
    // with SQL both are the same query (WHERE customer_id = ?).
    public List<OrderDetailDto> getOrdersByCustomerId(int customerId, String method) throws CustomException {
        if (!"index".equals(method) && !"scan".equals(method)) {
            throw new CustomException("method must be index or scan: " + method, OrderRules.INVALID_REQUEST);
        }
        List<OrderingOrders> orders = ordersRepository.getOrderingOrdersListByCustomerId(customerId);
        orders.sort(Comparator.comparing(OrderingOrders::getCreatedAt).reversed());
        List<OrderDetailDto> details = new ArrayList<>();
        for (OrderingOrders order : orders) {
            details.add(buildOrderDetail(order));
        }
        return details;
    }

    // CancelOrder: give back the stock and the credit, then mark the order CANCELLED.
    // The statements are kept. Two cancels of the same order at the same time both write the order
    // row: one of them fails with 40001 and is run again, then reads CANCELLED and gets 9802.
    public ResponseStatusDto cancelOrder(String orderId) throws CustomException {
        OrderingOrders order = ordersRepository.getOrderingOrders(
            OrderingOrders.builder().orderId(orderId).build());
        OrderRules.checkCancellable(orderId, order.getStatus());

        List<OrderingStatements> statements = statementsRepository.getOrderingStatementsListByPk(
            OrderingStatements.builder().orderId(orderId).build());
        for (OrderingStatements statement : statements) {
            InventoryItems item = itemsRepository.getInventoryItems(
                InventoryItems.builder().itemId(statement.getItemId()).build());
            item.setStock(item.getStock() + statement.getQty());
            itemsRepository.updateInventoryItems(item);
        }

        CustomerCustomers customer = customersRepository.getCustomerCustomers(
            CustomerCustomers.builder().customerId(order.getCustomerId()).build());
        customer.setCreditTotal(customer.getCreditTotal() - order.getTotalAmount());
        customersRepository.updateCustomerCustomers(customer);

        order.setStatus(OrderRules.STATUS_CANCELLED);
        ordersRepository.updateOrderingOrders(order);
        return ResponseStatusDto.builder().code(0).message("").build();
    }

    private OrderDetailDto buildOrderDetail(OrderingOrders order) {
        List<OrderingStatements> statements = statementsRepository.getOrderingStatementsListByPk(
            OrderingStatements.builder().orderId(order.getOrderId()).build());
        List<OrderDetailLineDto> lines = new ArrayList<>();
        for (OrderingStatements statement : statements) {
            InventoryItems item = itemsRepository.getInventoryItems(
                InventoryItems.builder().itemId(statement.getItemId()).build());
            lines.add(OrderDetailLineDto.builder()
                .lineNo(statement.getLineNo())
                .itemId(statement.getItemId())
                .itemName(item.getName())
                .qty(statement.getQty())
                .unitPrice(statement.getUnitPrice())
                .subtotal(statement.getUnitPrice() * statement.getQty())
                .build());
        }
        return OrderDetailDto.builder()
            .orderId(order.getOrderId())
            .customerId(order.getCustomerId())
            .createdAt(order.getCreatedAt())
            .status(order.getStatus())
            .totalAmount(order.getTotalAmount())
            .items(lines)
            .build();
    }
}
