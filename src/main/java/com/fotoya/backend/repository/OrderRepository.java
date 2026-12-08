package com.fotoya.backend.repository;

import com.fotoya.backend.model.Order;
import com.fotoya.backend.model.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByOrderNumber(String orderNumber);

    Optional<Order> findByMercadopagoPreferenceId(String preferenceId);

    Optional<Order> findByMercadopagoPaymentId(String mercadopagoPaymentId);

    Optional<Order> findByDownloadToken(String downloadToken);

    List<Order> findByBuyerEmailIgnoreCaseOrderByCreatedAtDesc(String buyerEmail);

    List<Order> findByStatusOrderByCreatedAtDesc(OrderStatus status);

    List<Order> findAllByOrderByCreatedAtDesc();
}
