package com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket.DTO;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ShiprocketCreateOrderResponse {
    @JsonProperty("order_id")
    private Long orderId;
    @JsonProperty("shipment_id")
    private Long shipmentId;
    private String status;
}
