package com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket;

import com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket.DTO.ShiprocketCreateOrderResponse;
import com.printcraft.printcraft_backend.DeliveryTracking.ShipRocket.DTO.ShiprocketOrderRequestBrainDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
///main class which will crete the order request
@Service
@Slf4j
@RequiredArgsConstructor
public class ShiprocketOrderService {
    // inject: ShiprocketAuthService, RestTemplate, and baseUrl via @Value
    private final ShiprocketAuthService shiprocketAuthService;
    @Value("${shiprocket.base-url}")
    private String baseUrl;
    private final RestTemplate restTemplate;
    public ShiprocketCreateOrderResponse createOrder(ShiprocketOrderRequestBrainDTO dto){
        //get the token.
        String token = shiprocketAuthService.getValidToken();
//       Headers are the label on the envelope: “this is JSON” and “here is my ID”
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(token); //who i am
        //  Envelope = headers + body
        HttpEntity<ShiprocketOrderRequestBrainDTO> request = new HttpEntity<>(dto,headers);
        // Send it  : so url+api-path --(POST)
        String finalUrl = baseUrl + "/orders/create/adhoc";
        try {
//         NOTE:->   restTemplate.exchange() method is a versatile, general-purpose HTTP client method in
//            Spring Boot used to send synchronous requests to external REST APIs or microservices with
//            complete control over the HTTP method, headers, and request body
            ResponseEntity<ShiprocketCreateOrderResponse> response = restTemplate.exchange(
                    finalUrl,
                    HttpMethod.POST,
                    request,
                    ShiprocketCreateOrderResponse.class
            );
            //after sending the POST-Api request we need to check the response
            ShiprocketCreateOrderResponse responseBody = response.getBody();
            //sanity check
            if(responseBody==null || responseBody.getOrderId()==null ||responseBody.getShipmentId()==null){
                throw new RuntimeException("Shiprocket returned an empty or invalid response");
            }
            //either, left a log for success blueprint
            log.info("Shiprocket order created: orderId={}, shipmentId={}", responseBody.getOrderId(),
                    responseBody.getShipmentId());
            return responseBody;

        } catch (HttpClientErrorException e) {
            // Shiprocket explains exactly what was wrong in the response body
            log.error("Shiprocket rejected the order: {}", e.getResponseBodyAsString());
            throw new RuntimeException("Shiprocket order creation failed: " + e.getResponseBodyAsString());
        }
        //to not get the request-hanging we have to ensure if shiprocket itself is reachable or not
        catch(RestClientException r){
            log.error("Shiprocket unreachable or failed: {}",r.getMessage());
            throw new RuntimeException("Shiprocket call failed: " + r.getMessage(), r);
        }
    }
}
