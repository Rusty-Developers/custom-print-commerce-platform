package com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket.Controller;

import com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket.DTO.ShiprocketCreateOrderResponse;
import com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket.DTO.ShiprocketOrderRequestBrainDTO;
import com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket.ShiprocketAuthService;
import com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket.ShiprocketOrderService;
import com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket.ShiprocketRequestBuilderService;
import com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket.ShiprocketRequestMapperService;
import com.printcraft.printcraft_backend.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Optional;

@RequiredArgsConstructor
@RestController
public class ShiprocketTestController {
    //injecting shiprockketservice
    private final ShiprocketAuthService shiprocketAuthService;
    //injecting orderrepository
    private final OrderRepository orderRepository;
    private final ShiprocketRequestMapperService shiprocketRequestMapperService;
    private final ShiprocketOrderService shiprocketOrderService;
    private final ShiprocketRequestBuilderService shiprocketRequestBuilderService;

    @GetMapping("/test/shiprocket/token")
    public String testToken() {
        return shiprocketAuthService.getValidToken();
    }

    @PostMapping("/test/shiprocket/{orderId}")
    public ResponseEntity<ShiprocketCreateOrderResponse> handleOrderResponse(
            @PathVariable("orderId") Long orderId) {
        ShiprocketOrderRequestBrainDTO dto = shiprocketRequestBuilderService.buildRequest(orderId);
        //pass the dto at createorder()
        return ResponseEntity.ok(shiprocketOrderService.createOrder(dto));
    }
}
