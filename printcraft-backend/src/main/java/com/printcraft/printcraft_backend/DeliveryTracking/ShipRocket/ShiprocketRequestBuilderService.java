package com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket;

import com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket.DTO.ShiprocketOrderRequestBrainDTO;
import com.printcraft.printcraft_backend.order.domain.Order;
import com.printcraft.printcraft_backend.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ShiprocketRequestBuilderService {
    private OrderRepository orderRepository;
    private final ShiprocketRequestMapperService shiprocketRequestMapperService;
    //to avoid Lazy-initillization-exception of hibernate
    @Transactional(readOnly = true)
    //readOnly = true -- make the session open until all nested object got access
    public ShiprocketOrderRequestBrainDTO buildRequest(Long orderId ) {
        //get the order details
        Order order = orderRepository.findById(orderId).orElseThrow(
                () -> new RuntimeException("Order not found: " + orderId)
        );
        return shiprocketRequestMapperService.map(order);
    }
}
