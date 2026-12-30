package com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket;

import com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket.DTO.ShiprocketOrderRequestBrainDTO;
import com.printcraft.printcraft_backend.order.domain.Order;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.List;

@Component
public class ShiprocketRequestMapperService {
        public ShiprocketOrderRequestBrainDTO map(Order order) {
            // build the item first (exactly one, since Order has a single Product)
            //building-> ShiprocketOrderItem [list of all order-items[]
            ShiprocketOrderItem item = ShiprocketOrderItem.builder()
                    .name(order.getProduct().getProductName())
                    .sku("SKU-" + order.getProduct().getId())
                    .units(1)
                    .sellingPrice(order.getFinalPrice())
                    .build();
            // then build and return the DTO using .builder()
            return ShiprocketOrderRequestBrainDTO.builder()
                    .orderId(order.getId())
                    .customerName(order.getAddress().getFullName())
                    .addressLine(order.getAddress().getAddressLine())
                    .city(order.getAddress().getCity())
                    .pinCode(order.getAddress().getPinCode())
                    .state(order.getAddress().getState())
                    .phoneNo(order.getAddress().getPhoneNo())
                    .orderItemsList(List.of(item))
                    .subTotal(order.getFinalPrice())
                    .orderDate(order.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")))
                    .pickupLocation("warehouse") //warehouse is the location from where they should pick up the order
                    .country("India")
                    .email(order.getUser().getEmail())
                    .shippingSameAsBilling(true)
                    .paymentMethod("Prepaid")
                    .length(40)  //static - for now
                    .breadth(30) //static - for now
                    .height(5)  //static - for now
                    .weight(1.0)  //static - for now
                    .build();  //static - for now
        }
}
