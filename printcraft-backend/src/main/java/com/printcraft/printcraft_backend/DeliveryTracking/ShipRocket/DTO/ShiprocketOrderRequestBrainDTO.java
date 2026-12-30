package com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket.DTO;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket.ShiprocketOrderItem;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
@Data
@Builder
public class ShiprocketOrderRequestBrainDTO {
    @JsonProperty("order_id")
    private Long orderId;
    @JsonProperty("billing_customer_name")
    private String customerName;
    @JsonProperty("billing_address")
    private  String addressLine;
    @JsonProperty("billing_city")
    private String city;
    @JsonProperty("billing_pincode")
    private Integer pinCode;
    @JsonProperty("billing_state")
    private String state;
    @JsonProperty("billing_phone")
    private String phoneNo;
    //as may be 1/more than products so an array necessary --> better list
    @JsonProperty("order_items")
    private List<ShiprocketOrderItem> orderItemsList;
    //basically it would be size of the List
    @JsonProperty("sub_total")
    private BigDecimal subTotal;
    @JsonProperty("order_date")
    private String orderDate;

    @JsonProperty("pickup_location")
    private String pickupLocation;

    @JsonProperty("billing_country")
    private String country;

    @JsonProperty("billing_email")
    private String email;

    @JsonProperty("shipping_is_billing")
    private Boolean shippingSameAsBilling;

    @JsonProperty("payment_method")
    private String paymentMethod;
    private Integer length;   // cm
    private Integer breadth;  // cm
    private Integer height;   // cm
    private Double weight;    // kg

}

